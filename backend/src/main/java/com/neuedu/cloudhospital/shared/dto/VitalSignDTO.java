package com.neuedu.cloudhospital.shared.dto;

/** 体征。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record VitalSignDTO(
        /** 项目 */
        @jakarta.validation.constraints.NotBlank String name,
        /** 测量值 */
        @jakarta.validation.constraints.NotBlank String value,
        /** 计量单位 */
        @jakarta.validation.constraints.NotBlank String unit
) {}
