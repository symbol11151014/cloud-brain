package com.neuedu.cloudhospital.modules.record.service;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import java.util.*;
import static com.neuedu.cloudhospital.modules.record.service.RecordFailure.*;
import com.neuedu.cloudhospital.shared.api.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public record RecordAccess(ObjectProvider<EncounterApi> encounters, ObjectProvider<PatientQueryApi> patients,
                           ObjectProvider<DiagnosisQueryApi> diagnoses, ObjectProvider<PrescriptionQueryApi> prescriptions,
                           ObjectProvider<TriageQueryApi> triage) {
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

    public EncounterDTO doctor(long id) {
        var u = user();
        allow(u.role()==Role.DOCTOR && u.doctorId()!=null);
        var e = encounters.getObject().getEncounter(id);
        allow(Objects.equals(id,e.encounterId()) && u.doctorId().equals(e.doctorId()));
        return e;
    }

    public EncounterDTO active(long id) {
        var e = doctor(id);
        check(e.status()==EncounterStatus.IN_PROGRESS,"仅接诊中的就诊允许操作");
        return e;
    }

    public List<DiagnosisDTO> confirmed(long visit) {
        var list = diagnoses.getObject().listConfirmedDiagnoses(visit);
        allow(list.stream().allMatch(d -> d.encounterId()==visit && d.status()==DiagnosisStatus.CONFIRMED));
        return list.stream().sorted(Comparator.comparing(DiagnosisDTO::diagnosisId)).toList();
    }

    public List<PrescriptionDTO> medications(long visit) {
        var list = prescriptions.getObject().listConfirmedPrescriptions(visit);
        allow(list.stream().allMatch(p -> p.encounterId()==visit && p.status()==PrescriptionStatus.CONFIRMED));
        return list.stream().sorted(Comparator.comparing(PrescriptionDTO::prescriptionId)).toList();
    }
}
