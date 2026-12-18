package com.neuedu.cloudhospital.shared.dto;

/** 科室。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record DepartmentDTO(
        /** 科室编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long departmentId,
        /** 科室编码 */
        @jakarta.validation.constraints.NotBlank String code,
        /** 科室名称 */
        @jakarta.validation.constraints.NotBlank String name,
        /** 简介 */
        @jakarta.validation.constraints.NotBlank String description
) {}
