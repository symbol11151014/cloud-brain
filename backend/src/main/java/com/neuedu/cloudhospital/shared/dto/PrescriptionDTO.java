package com.neuedu.cloudhospital.shared.dto;

/** 处方。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record PrescriptionDTO(
        /** 处方编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long prescriptionId,
        /** 就诊编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long encounterId,
        /** 医生编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long doctorId,
        /** 诊断编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long diagnosisId,
        /** 处方状态 */
        @jakarta.validation.constraints.NotNull com.neuedu.cloudhospital.shared.enums.PrescriptionStatus status,
        /** 处方明细 */
        @jakarta.validation.constraints.NotEmpty @jakarta.validation.Valid java.util.List<PrescriptionItemDTO> items,
        /** 修订号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Integer version,
        /** 确认时间 */
        java.time.OffsetDateTime confirmedAt
) {}
