package com.neuedu.cloudhospital.shared.api;

import java.util.Optional;
import com.neuedu.cloudhospital.shared.dto.TriageSummaryDTO;

/** 由提供方在模块 facade 中实现，调用身份来自受信上下文。 */
public interface TriageQueryApi {
    Optional<TriageSummaryDTO> findSummary(Long encounterId);
}
