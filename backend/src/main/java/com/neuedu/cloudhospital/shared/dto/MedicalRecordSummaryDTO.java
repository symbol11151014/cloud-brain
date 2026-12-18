package com.neuedu.cloudhospital.shared.dto;

/** 病历摘要。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record MedicalRecordSummaryDTO(
        /** 病历编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long recordId,
        /** 就诊编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long encounterId,
        /** 患者编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long patientId,
        /** 医生编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long doctorId,
        /** 归档状态 */
        @jakarta.validation.constraints.NotNull com.neuedu.cloudhospital.shared.enums.RecordStatus status,
        /** 修订号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Integer version,
        /** 归档时间 */
        java.time.OffsetDateTime archivedAt
) {}
