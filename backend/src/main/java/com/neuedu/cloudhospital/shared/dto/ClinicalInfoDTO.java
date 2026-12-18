package com.neuedu.cloudhospital.shared.dto;

/** 临床信息。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record ClinicalInfoDTO(
        /** 就诊编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long encounterId,
        /** 主诉 */
        @jakarta.validation.constraints.NotBlank String chiefComplaint,
        /** 现病史 */
        @jakarta.validation.constraints.NotBlank String presentIllness,
        /** 现病治疗情况 */
        String treatmentHistory,
        /** 体格检查 */
        String physicalExamination,
        /** 体征列表 */
        @jakarta.validation.Valid java.util.List<VitalSignDTO> vitalSigns
) {}
