package com.neuedu.cloudhospital.shared.dto;

/** 候诊及患者就诊历史列表项，提供必要展示信息，不包含完整患者档案。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record EncounterQueueItemDTO(
        /** 就诊编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long encounterId,
        /** 患者编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long patientId,
        /** 接诊医生编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long doctorId,
        /** 科室编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long departmentId,
        /** 挂号编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long registrationId,
        /** 挂号时保存的患者姓名快照 */
        @jakarta.validation.constraints.NotBlank String patientName,
        /** 挂号时保存的病历号快照 */
        @jakarta.validation.constraints.NotBlank String medicalRecordNo,
        /** 当前排班下的候诊号序 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Integer queueNumber,
        /** 科室名称 */
        @jakarta.validation.constraints.NotBlank String departmentName,
        /** 出诊日期，用于展示；本契约暂不提供按日期筛选参数 */
        @jakarta.validation.constraints.NotNull java.time.LocalDate visitDate,
        /** 出诊时段 */
        @jakarta.validation.constraints.NotNull com.neuedu.cloudhospital.shared.enums.VisitSlot timeSlot,
        /** 就诊状态 */
        @jakarta.validation.constraints.NotNull com.neuedu.cloudhospital.shared.enums.EncounterStatus status
) {}
