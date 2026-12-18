package com.neuedu.cloudhospital.shared.api;

import com.neuedu.cloudhospital.shared.dto.EncounterDTO;

/** 由提供方在模块 facade 中实现，调用身份来自受信上下文。 */
public interface EncounterApi {
    EncounterDTO getEncounter(Long encounterId);
    /** 在同一短事务内锁定就诊，在 action 中复核状态并写入。禁止执行远程调用。 */
    <T> T withWriteLock(Long encounterId, java.util.function.Function<EncounterDTO, T> action);
    EncounterDTO start(Long encounterId, String idempotencyKey);
    EncounterDTO complete(Long encounterId, String idempotencyKey);
}
