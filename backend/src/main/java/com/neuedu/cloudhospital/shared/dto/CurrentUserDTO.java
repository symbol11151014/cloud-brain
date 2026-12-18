package com.neuedu.cloudhospital.shared.dto;

/** 当前用户。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record CurrentUserDTO(
        /** 账号编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long userId,
        /** 当前角色 */
        @jakarta.validation.constraints.NotNull com.neuedu.cloudhospital.shared.enums.Role role,
        /** 患者角色必填 */
        @jakarta.validation.constraints.Positive Long patientId,
        /** 医生角色必填 */
        @jakarta.validation.constraints.Positive Long doctorId
) {}
