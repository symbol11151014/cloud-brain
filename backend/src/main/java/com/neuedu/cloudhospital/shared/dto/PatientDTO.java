package com.neuedu.cloudhospital.shared.dto;

/** 患者。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record PatientDTO(
        /** 患者编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long patientId,
        /** 病历号 */
        @jakarta.validation.constraints.NotBlank String medicalRecordNo,
        /** 姓名 */
        @jakarta.validation.constraints.NotBlank String name,
        /** 性别 */
        @jakarta.validation.constraints.NotNull com.neuedu.cloudhospital.shared.enums.Gender gender,
        /** 出生日期 */
        @jakarta.validation.constraints.NotNull java.time.LocalDate birthDate
) {}
