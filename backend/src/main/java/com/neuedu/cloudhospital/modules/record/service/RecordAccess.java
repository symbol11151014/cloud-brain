package com.neuedu.cloudhospital.modules.record.service;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.exception.ErrorCode;
import static com.neuedu.cloudhospital.modules.record.service.RecordFailure.*;
import com.neuedu.cloudhospital.shared.api.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** 集中处理身份和跨组查询。通过 ObjectProvider 在实际调用时取得对应模块的实现。 */
@Component
public record RecordAccess(ObjectProvider<EncounterApi> encounters, ObjectProvider<PatientQueryApi> patients,
                           ObjectProvider<DiagnosisQueryApi> diagnoses, ObjectProvider<PrescriptionQueryApi> prescriptions,
                           ObjectProvider<TriageQueryApi> triage) {
    /** 只读取服务端认证上下文。页面和大模型都不能指定当前操作人。 */
    public CurrentUserDTO user() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof CurrentUserDTO u)
                || u.userId() == null || u.role()==null)
            throw new RecordFailure(401,20001,"请先登录");
        return u;
    }

    public void patient(long id) {
        var u = user();
        if (u.role()==Role.PATIENT) allow(Objects.equals(u.patientId(),id));
        else {
            allow(u.role()==Role.DOCTOR && u.doctorId()!=null);
            // 一组 getPatient 负责校验该医生对目标患者的访问范围。
            allow(Objects.equals(patients.getObject().getPatient(id).patientId(),id));
        }
    }

    /** 既要有医生角色，也要是这次就诊的接诊医生。 */
    public EncounterDTO doctor(long id) {
        var u = user();
        allow(u.role()==Role.DOCTOR && u.doctorId()!=null);
        var e = encounterCall(() -> encounters.getObject().getEncounter(id));
        allow(Objects.equals(id,e.encounterId()) && u.doctorId().equals(e.doctorId()));
        return e;
    }

    <T> T withWriteLock(long id, Function<EncounterDTO,T> work) {
        return encounterCall(() -> encounters.getObject().withWriteLock(id,work));
    }

    // EncounterApi 未声明公共异常。仅识别就诊服务已知的状态码组合，避免依赖其实现类。
    private static <T> T encounterCall(Supplier<T> request) {
        try {
            return request.get();
        } catch (RuntimeException ex) {
            var type = ex.getClass();
            if (!type.getName().equals("com.neuedu.cloudhospital.modules.triage.service.EncounterService$Failure"))
                throw ex;
            try {
                int status = type.getField("status").getInt(ex);
                int code = type.getField("code").getInt(ex);
                for (var error : ErrorCode.values()) {
                    if (error.status().is4xxClientError() && error.status().value()==status && error.code()==code)
                        throw new BizException(error);
                }
            } catch (ReflectiveOperationException | IllegalArgumentException ignored) {
                // 若对方调整了异常结构，保留原始错误。
            }
            throw ex;
        }
    }

    public EncounterDTO active(long id) {
        var e = doctor(id);
        check(e.status()==EncounterStatus.IN_PROGRESS,"仅接诊中的就诊允许操作");
        return e;
    }

    /** 先核对就诊编号和确认状态，再按编号排序，避免仅因返回顺序变化而要求重新审核。 */
    public List<DiagnosisDTO> confirmed(long visit) {
        var list = diagnoses.getObject().listConfirmedDiagnoses(visit);
        allow(list.stream().allMatch(d -> d.encounterId()==visit && d.status()==DiagnosisStatus.CONFIRMED));
        return list.stream().sorted(Comparator.comparing(DiagnosisDTO::diagnosisId)).toList();
    }

    /** 病历只引用已确认处方。是否还存在未处理的草稿，在归档时另外查询。 */
    public List<PrescriptionDTO> medications(long visit) {
        var list = prescriptions.getObject().listConfirmedPrescriptions(visit);
        allow(list.stream().allMatch(p -> p.encounterId()==visit && p.status()==PrescriptionStatus.CONFIRMED));
        return list.stream().sorted(Comparator.comparing(PrescriptionDTO::prescriptionId)).toList();
    }
}
