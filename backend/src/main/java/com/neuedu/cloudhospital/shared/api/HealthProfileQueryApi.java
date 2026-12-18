package com.neuedu.cloudhospital.shared.api;

import com.neuedu.cloudhospital.shared.dto.HealthProfileDTO;

/** 由提供方在模块 facade 中实现，调用身份来自受信上下文。 */
public interface HealthProfileQueryApi {
    HealthProfileDTO getHealthProfile(Long patientId);
}
