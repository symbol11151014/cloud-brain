package com.neuedu.cloudhospital.modules.base.facade;

import com.neuedu.cloudhospital.modules.base.service.PatientService;
import com.neuedu.cloudhospital.shared.api.PatientQueryApi;
import com.neuedu.cloudhospital.shared.dto.PatientDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** PatientQueryApi 的唯一实现：一 → 二、三。内部返回 DTO，不暴露实体与 Mapper。 */
@Service
@Profile({"mysql", "test"})
public class PatientQueryFacade implements PatientQueryApi {

    private final PatientService patientService;

    public PatientQueryFacade(PatientService patientService) {
        this.patientService = patientService;
    }

    @Override
    public PatientDTO getPatient(Long patientId) {
        return patientService.getForInternal(patientId);
    }
}
