package com.neuedu.cloudhospital.shared.dto;

/** 药品。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record DrugDTO(
        /** 药品编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long drugId,
        /** 药品编码 */
        @jakarta.validation.constraints.NotBlank String drugCode,
        /** 药品名 */
        @jakarta.validation.constraints.NotBlank String name,
        /** 规格 */
        @jakarta.validation.constraints.NotBlank String specification,
        /** 计量单位 */
        @jakarta.validation.constraints.NotBlank String unit
) {}
