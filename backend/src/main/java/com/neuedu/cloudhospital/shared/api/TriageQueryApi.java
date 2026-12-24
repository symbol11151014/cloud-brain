package com.neuedu.cloudhospital.shared.api;

import java.util.Optional;
import com.neuedu.cloudhospital.shared.dto.TriageSummaryDTO;

/** 由提供方在模块 facade 中实现，调用身份来自受信上下文。 */
public interface TriageQueryApi {
    /** 先校验就诊与权限。仅存在且可访问的就诊没有摘要时返回 empty（HTTP 204），就诊不存在报 404。 */
    Optional<TriageSummaryDTO> findSummary(Long encounterId);
}
