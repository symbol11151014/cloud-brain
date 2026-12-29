package com.neuedu.cloudhospital.shared.dto;

/** 挂号。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record RegistrationDTO(
        /** 挂号编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long registrationId,
        /** 患者编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long patientId,
        /** 排班编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long scheduleId,
        /** 就诊编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long encounterId,
        /** 导诊会话编号，以挂号记录的数据库值为准；直接挂号时为空并省略此字段 */
        @jakarta.validation.constraints.Positive Long sessionId,
        /** 挂号状态 */
        @jakarta.validation.constraints.NotNull com.neuedu.cloudhospital.shared.enums.RegistrationStatus status
) {}
