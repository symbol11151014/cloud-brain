package com.neuedu.cloudhospital.shared.dto;

/** 医生确认诊断。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record DiagnosisDTO(
        /** 诊断编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long diagnosisId,
        /** 就诊编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long encounterId,
        /** 诊断编码 */
        @jakarta.validation.constraints.NotBlank String diagnosisCode,
        /** 诊断名称 */
        @jakarta.validation.constraints.NotBlank String diagnosisName,
        /** 确认状态 */
        @jakarta.validation.constraints.NotNull com.neuedu.cloudhospital.shared.enums.DiagnosisStatus status
) {}
