package com.neuedu.cloudhospital.shared.dto;

/** 导诊摘要。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record TriageSummaryDTO(
        /** 挂号前省略的就诊编号 */
        @jakarta.validation.constraints.Positive Long encounterId,
        /** 主诉 */
        @jakarta.validation.constraints.NotBlank String chiefComplaint,
        /** 症状 */
        @jakarta.validation.constraints.NotEmpty java.util.List<String> symptoms,
        /** 持续时间 */
        String duration,
        /** 建议科室编号 */
        @jakarta.validation.constraints.Positive Long recommendedDepartmentId
) {}
