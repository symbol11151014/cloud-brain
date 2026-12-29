package com.neuedu.cloudhospital.modules.triage.service;

import com.neuedu.cloudhospital.modules.base.service.ScheduleQuotaService;
import com.neuedu.cloudhospital.modules.triage.mapper.RegistrationStore;
import com.neuedu.cloudhospital.shared.api.DoctorQueryApi;
import com.neuedu.cloudhospital.shared.api.PatientQueryApi;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.dto.RegistrationDTO;
import com.neuedu.cloudhospital.shared.enums.Role;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "prod"})
public class RegistrationService {
    public static class Failure extends RuntimeException {
        public final int status;
        public final int code;

        public Failure(int status, int code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }
    }

    private final RegistrationStore store;
    private final ScheduleQuotaService quota;
    private final PatientQueryApi patients;
    private final DoctorQueryApi doctors;
    private final InterviewService interviews;

    public RegistrationService(
            RegistrationStore store,
            ScheduleQuotaService quota,
            PatientQueryApi patients,
            DoctorQueryApi doctors,
            InterviewService interviews) {
        this.store = store;
        this.quota = quota;
        this.patients = patients;
        this.doctors = doctors;
        this.interviews = interviews;
    }

    // READ COMMITTED avoids cross-schedule supremum/gap locks in nextQueueNumber.
    // Same-schedule queue assignment remains serialized by the base_schedule row lock.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RegistrationDTO create(String scheduleIdValue, String sessionIdValue,
            boolean confirmed, String requestKey) {
        CurrentUserDTO user = currentPatient();
        long scheduleId = parseId(scheduleIdValue, "排班编号");
        Long sessionId = sessionIdValue == null ? null : parseId(sessionIdValue, "会话编号");
        if (!confirmed) {
            throw new Failure(422, 10022, "请先确认挂号");
        }
        validateRequestKey(requestKey);

        long patientId = user.patientId();
        String requestHash = hash(scheduleId + ":" + (sessionId == null ? "direct" : sessionId));
        var claim = store.claim(patientId, requestKey, requestHash);
        if (!claim.requestHash().equals(requestHash)) {
            throw new Failure(409, 10009, "幂等键已用于不同的挂号请求");
        }
        if (claim.registrationId() != null) {
            return store.registration(claim.registrationId())
                    .orElseThrow(() -> new Failure(409, 10009, "挂号幂等记录不完整"));
        }

        // 幂等重放先返回已提交结果，不再依赖患者资料、会话状态或摘要服务的当前状态。
        var patient = patients.getPatient(patientId);
        if (patient == null || !patient.patientId().equals(patientId)) {
            throw new Failure(404, 10004, "患者资料不存在");
        }
        if (sessionId != null) {
            interviews.verifyOwnership(sessionId, patientId);
            interviews.summary(sessionId);
        }

        if (store.registrationExists(patientId, scheduleId)) {
            throw new Failure(409, 10009, "您已预约该排班");
        }
        var schedule = store.schedule(scheduleId)
                .orElseThrow(() -> new Failure(404, 10004, "排班不存在"));
        var doctor = doctors.getDoctor(schedule.doctorId());
        if (doctor == null || !doctor.doctorId().equals(schedule.doctorId())
                || !doctor.departmentId().equals(schedule.departmentId())) {
            throw new Failure(422, 10022, "排班的医生或科室资料不一致");
        }

        // reserve 使用 REQUIRED 加入当前事务；后续任一写入失败时由事务回滚扣号。
        quota.reserve(scheduleId);
        try {
            int queueNumber = store.nextQueueNumber(scheduleId);
            long registrationId = store.insertRegistration(sessionId, patientId, scheduleId,
                    patient.name(), patient.medicalRecordNo(), queueNumber);
            long encounterId = store.insertEncounter(
                    registrationId, patientId, schedule.doctorId(), schedule.departmentId());
            store.completeIdempotency(patientId, requestKey, registrationId);
            return new RegistrationDTO(registrationId, patientId, scheduleId, encounterId,
                    com.neuedu.cloudhospital.shared.enums.RegistrationStatus.BOOKED);
        } catch (DuplicateKeyException ex) {
            throw new Failure(409, 10009, "该挂号已由其他请求创建");
        }
    }

    @Transactional(readOnly = true)
    public RegistrationDTO detail(long registrationId) {
        CurrentUserDTO user = currentPatient();
        if (registrationId <= 0) {
            throw new Failure(400, 10001, "挂号编号无效");
        }
        RegistrationDTO result = store.registration(registrationId)
                .orElseThrow(() -> new Failure(404, 10004, "挂号不存在"));
        if (!result.patientId().equals(user.patientId())) {
            throw new Failure(403, 20003, "无权查看该挂号");
        }
        return result;
    }

    private CurrentUserDTO currentPatient() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof CurrentUserDTO user)) {
            throw new Failure(401, 20001, "请先登录");
        }
        if (user.role() != Role.PATIENT || user.patientId() == null || user.patientId() <= 0) {
            throw new Failure(403, 20003, "仅患者可挂号");
        }
        return user;
    }

    private static void validateRequestKey(String requestKey) {
        if (!TriageIdempotencyKeys.isValid(requestKey)) {
            throw new Failure(400, 10001,
                    "Idempotency-Key 仅允许 ASCII 字母、数字、下划线和连字符，长度为 1-128");
        }
    }

    private static long parseId(String value, String name) {
        if (value == null || !value.matches("^[1-9][0-9]{0,18}$")) {
            throw new Failure(400, 10001, name + "无效");
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            throw new Failure(400, 10001, name + "超出范围");
        }
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
