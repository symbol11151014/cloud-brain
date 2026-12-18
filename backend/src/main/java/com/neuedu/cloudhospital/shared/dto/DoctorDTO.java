package com.neuedu.cloudhospital.shared.dto;

/** 医生。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record DoctorDTO(
        /** 医生编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long doctorId,
        /** 姓名 */
        @jakarta.validation.constraints.NotBlank String name,
        /** 科室编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long departmentId,
        /** 职称 */
        @jakarta.validation.constraints.NotBlank String title,
        /** 擅长方向 */
        @jakarta.validation.constraints.NotBlank String specialty
) {}
