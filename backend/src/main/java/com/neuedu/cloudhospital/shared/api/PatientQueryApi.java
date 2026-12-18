package com.neuedu.cloudhospital.shared.api;

import com.neuedu.cloudhospital.shared.dto.PatientDTO;

/** 由提供方在模块 facade 中实现，调用身份来自受信上下文。 */
public interface PatientQueryApi {
    PatientDTO getPatient(Long patientId);
}
