package com.neuedu.cloudhospital.modules.triage.service;

import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.modules.triage.encounter.domain.EncounterTransition;
import com.neuedu.cloudhospital.modules.triage.mapper.RegistrationStore;
import com.neuedu.cloudhospital.shared.api.EncounterApi;
import com.neuedu.cloudhospital.shared.api.MedicalRecordQueryApi;
import com.neuedu.cloudhospital.shared.api.PrescriptionQueryApi;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.dto.EncounterDTO;
import com.neuedu.cloudhospital.shared.dto.EncounterQueueItemDTO;
import com.neuedu.cloudhospital.shared.enums.EncounterStatus;
import com.neuedu.cloudhospital.shared.enums.RegistrationStatus;
import com.neuedu.cloudhospital.shared.enums.Role;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.function.Function;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "prod"})
public class EncounterService implements EncounterApi {
    public static class Failure extends RuntimeException {
        public final int status;
        public final int code;

        public Failure(int status, int code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }
    }

    private static final ZoneId HOSPITAL_ZONE = ZoneId.of("Asia/Shanghai");

    private final RegistrationStore store;
    private final ObjectProvider<MedicalRecordQueryApi> medicalRecords;
    private final ObjectProvider<PrescriptionQueryApi> prescriptions;
    private final Clock clock;

    @Autowired
    public EncounterService(
            RegistrationStore store,
            ObjectProvider<MedicalRecordQueryApi> medicalRecords,
            ObjectProvider<PrescriptionQueryApi> prescriptions) {
        this(store, medicalRecords, prescriptions, Clock.system(HOSPITAL_ZONE));
    }

    EncounterService(
            RegistrationStore store,
            ObjectProvider<MedicalRecordQueryApi> medicalRecords,
            ObjectProvider<PrescriptionQueryApi> prescriptions,
            Clock clock) {
        this.store = store;
        this.medicalRecords = medicalRecords;
        this.prescriptions = prescriptions;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public EncounterDTO getEncounter(Long encounterId) {
        if (encounterId == null || encounterId <= 0) {
            throw new Failure(400, 10001, "就诊编号无效");
        }
        var encounter = store.encounter(encounterId, false)
                .orElseThrow(() -> new Failure(404, 10004, "就诊不存在"));
        authorizeRelated(encounter);
        return encounter.toDto();
    }

    @Override
    @Transactional
    public <T> T withWriteLock(Long encounterId, Function<EncounterDTO, T> action) {
        if (encounterId == null || encounterId <= 0 || action == null) {
            throw new Failure(400, 10001, "就诊编号或操作无效");
        }
        var encounter = store.encounter(encounterId, true)
                .orElseThrow(() -> new Failure(404, 10004, "就诊不存在"));
        authorizeDoctor(encounter);
        if (encounter.status() != EncounterStatus.IN_PROGRESS) {
            throw new Failure(409, 10009, "只有接诊中的就诊允许写入");
        }
        return action.apply(encounter.toDto());
    }

    @Override
    @Transactional
    public EncounterDTO start(Long encounterId, String idempotencyKey) {
        validateWrite(encounterId, idempotencyKey);
        var encounter = store.encounter(encounterId, true)
                .orElseThrow(() -> new Failure(404, 10004, "就诊不存在"));
        authorizeDoctor(encounter);
        // Only the first start of a WAITING encounter is date-limited. Replays and
        // IN_PROGRESS encounters must remain usable across midnight.
        if (encounter.status() == EncounterStatus.WAITING) {
            validateStartDate(encounter);
        }
        var claim = store.claimEncounterAction(encounterId, "startEncounter", idempotencyKey,
                actionHash("startEncounter", encounterId));
        if (!claim.requestKey().equals(idempotencyKey)
                || !claim.requestHash().equals(actionHash("startEncounter", encounterId))) {
            throw new Failure(409, 10009, "Idempotency-Key 已用于其他接诊请求");
        }
        if (claim.completed()) {
            if (encounter.status() == EncounterStatus.IN_PROGRESS
                    && encounter.registrationStatus() == RegistrationStatus.CHECKED_IN) {
                return encounter.toDto();
            }
            throw new Failure(409, 10009, "接诊幂等记录与就诊状态不一致");
        }
        EncounterTransition transition;
        try {
            transition = EncounterTransition.start(encounter.registrationStatus(), encounter.status());
        } catch (IllegalStateException ex) {
            throw new Failure(409, 10009, ex.getMessage());
        }
        store.updateStarted(encounter);
        store.completeEncounterAction(encounterId, "startEncounter");
        return new EncounterDTO(encounter.encounterId(), encounter.patientId(), encounter.doctorId(),
                encounter.departmentId(), encounter.registrationId(), transition.encounterStatus());
    }

    @Override
    @Transactional
    public EncounterDTO complete(Long encounterId, String idempotencyKey) {
        validateWrite(encounterId, idempotencyKey);
        var encounter = store.encounter(encounterId, true)
                .orElseThrow(() -> new Failure(404, 10004, "就诊不存在"));
        authorizeDoctor(encounter);
        var claim = store.claimEncounterAction(encounterId, "completeEncounter", idempotencyKey,
                actionHash("completeEncounter", encounterId));
        if (!claim.requestKey().equals(idempotencyKey)
                || !claim.requestHash().equals(actionHash("completeEncounter", encounterId))) {
            throw new Failure(409, 10009, "Idempotency-Key 已用于其他完成请求");
        }
        if (claim.completed()) {
            if (encounter.status() == EncounterStatus.COMPLETED
                    && encounter.registrationStatus() == RegistrationStatus.CHECKED_IN) {
                return encounter.toDto();
            }
            throw new Failure(409, 10009, "完成幂等记录与就诊状态不一致");
        }

        EncounterTransition transition;
        try {
            transition = EncounterTransition.complete(encounter.registrationStatus(), encounter.status());
        } catch (IllegalStateException ex) {
            throw new Failure(409, 10009, ex.getMessage());
        }
        MedicalRecordQueryApi recordApi = medicalRecords.getIfAvailable();
        PrescriptionQueryApi prescriptionApi = prescriptions.getIfAvailable();
        if (recordApi == null || prescriptionApi == null) {
            throw new Failure(503, 10000, "病历或处方服务暂不可用");
        }
        if (!recordApi.isArchived(encounter.encounterId())) {
            throw new Failure(409, 10009, "病历归档后才能完成就诊");
        }
        if (prescriptionApi.hasDrafts(encounter.encounterId())) {
            throw new Failure(409, 10009, "请先处理未确认处方");
        }
        store.updateCompleted(encounter.encounterId());
        store.completeEncounterAction(encounterId, "completeEncounter");
        return new EncounterDTO(encounter.encounterId(), encounter.patientId(), encounter.doctorId(),
                encounter.departmentId(), encounter.registrationId(), transition.encounterStatus());
    }

    @Transactional(readOnly = true)
    public PageResult<EncounterQueueItemDTO> list(String status, LocalDate visitDate, int pageNum, int pageSize) {
        if (pageNum < 1 || pageSize < 1 || pageSize > 100) {
            throw new Failure(400, 10001, "分页参数无效");
        }
        EncounterStatus parsed = null;
        if (status != null && !status.isBlank()) {
            try {
                parsed = EncounterStatus.valueOf(status);
            } catch (IllegalArgumentException ex) {
                throw new Failure(400, 10001, "就诊状态无效");
            }
        }
        CurrentUserDTO user = currentUser();
        if (user.role() == Role.PATIENT && user.patientId() != null && user.patientId() > 0) {
            return store.pageForPatient(user.patientId(), parsed, visitDate, pageNum, pageSize);
        }
        if (user.role() == Role.DOCTOR && user.doctorId() != null && user.doctorId() > 0) {
            return store.pageForDoctor(user.doctorId(), parsed, visitDate, pageNum, pageSize);
        }
        throw new Failure(403, 20003, "当前身份无法查询就诊列表");
    }

    private void authorizeRelated(RegistrationStore.EncounterRow encounter) {
        CurrentUserDTO user = currentUser();
        boolean patientOwns = user.role() == Role.PATIENT && user.patientId() != null
                && user.patientId() == encounter.patientId();
        boolean doctorOwns = user.role() == Role.DOCTOR && user.doctorId() != null
                && user.doctorId() == encounter.doctorId();
        if (!patientOwns && !doctorOwns) {
            throw new Failure(403, 20003, "无权查看该就诊");
        }
    }

    private void authorizeDoctor(RegistrationStore.EncounterRow encounter) {
        CurrentUserDTO user = currentUser();
        if (user.role() != Role.DOCTOR || user.doctorId() == null || user.doctorId() <= 0) {
            throw new Failure(403, 20003, "仅接诊医生可执行此操作");
        }
        if (!user.doctorId().equals(encounter.doctorId())) {
            throw new Failure(403, 20003, "仅负责该就诊的医生可执行此操作");
        }
    }

    private static CurrentUserDTO currentUser() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof CurrentUserDTO user)) {
            throw new Failure(401, 20001, "请先登录");
        }
        return user;
    }

    private void validateStartDate(RegistrationStore.EncounterRow encounter) {
        LocalDate visitDate = encounter.visitDate();
        if (visitDate == null) {
            throw new Failure(409, 10009, "就诊缺少出诊日期，不能开始接诊");
        }
        LocalDate today = LocalDate.now(clock);
        if (visitDate.isBefore(today)) {
            throw new Failure(409, 10009, "出诊日期已过，不能开始接诊");
        }
        if (visitDate.isAfter(today)) {
            throw new Failure(409, 10009, "尚未到出诊日期，不能开始接诊");
        }
    }

    private static void validateWrite(Long encounterId, String idempotencyKey) {
        if (encounterId == null || encounterId <= 0) {
            throw new Failure(400, 10001, "就诊编号无效");
        }
        if (!TriageIdempotencyKeys.isValid(idempotencyKey)) {
            throw new Failure(400, 10001,
                    "Idempotency-Key 仅允许 ASCII 字母、数字、下划线和连字符，长度为 1-128");
        }
    }

    private static String actionHash(String operation, long encounterId) {
        try {
            String value = operation + ":" + encounterId;
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
