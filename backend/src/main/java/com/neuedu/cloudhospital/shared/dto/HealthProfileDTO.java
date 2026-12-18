package com.neuedu.cloudhospital.shared.dto;

/** 健康资料。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record HealthProfileDTO(
        /** 患者编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long patientId,
        /** 既往史 */
        String pastHistory,
        /** 过敏史 */
        java.util.List<String> allergies,
        /** 当前用药 */
        java.util.List<String> currentMedications
) {}
