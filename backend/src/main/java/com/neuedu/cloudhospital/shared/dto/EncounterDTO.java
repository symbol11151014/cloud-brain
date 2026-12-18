package com.neuedu.cloudhospital.shared.dto;

/** 就诊。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record EncounterDTO(
        /** 就诊编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long encounterId,
        /** 患者编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long patientId,
        /** 接诊医生编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long doctorId,
        /** 科室编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long departmentId,
        /** 挂号编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long registrationId,
        /** 就诊状态 */
        @jakarta.validation.constraints.NotNull com.neuedu.cloudhospital.shared.enums.EncounterStatus status
) {}
