package com.neuedu.cloudhospital.shared.dto;

/** 处方明细。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record PrescriptionItemDTO(
        /** 药品编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long drugId,
        /** 药品名 */
        @jakarta.validation.constraints.NotBlank String drugName,
        /** 单次用量含单位 */
        @jakarta.validation.constraints.NotBlank String dosage,
        /** 频次 */
        @jakarta.validation.constraints.NotBlank String frequency,
        /** 给药途径 */
        @jakarta.validation.constraints.NotBlank String route,
        /** 疗程 */
        @jakarta.validation.constraints.NotBlank String duration,
        /** 总量 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive @jakarta.validation.constraints.Digits(integer = 9, fraction = 3) java.math.BigDecimal quantity,
        /** 总量单位 */
        @jakarta.validation.constraints.NotBlank String unit
) {}
