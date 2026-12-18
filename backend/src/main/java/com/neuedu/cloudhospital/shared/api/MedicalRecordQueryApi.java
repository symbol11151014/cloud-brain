package com.neuedu.cloudhospital.shared.api;

import java.util.List;
import com.neuedu.cloudhospital.shared.dto.MedicalRecordSummaryDTO;

/** 由提供方在模块 facade 中实现，调用身份来自受信上下文。 */
public interface MedicalRecordQueryApi {
    boolean isArchived(Long encounterId);
    List<MedicalRecordSummaryDTO> listArchived(Long patientId);
}
