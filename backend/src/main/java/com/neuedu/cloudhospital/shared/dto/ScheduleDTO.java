package com.neuedu.cloudhospital.shared.dto;

/** 排班。由 OpenAPI 生成，修改契约后运行 pnpm contracts。 */
public record ScheduleDTO(
        /** 排班编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long scheduleId,
        /** 医生编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long doctorId,
        /** 科室编号 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long departmentId,
        /** 出诊日期 */
        @jakarta.validation.constraints.NotNull java.time.LocalDate visitDate,
        /** 时段 */
        @jakarta.validation.constraints.NotNull com.neuedu.cloudhospital.shared.enums.VisitSlot timeSlot,
        /** 剩余号源 */
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.PositiveOrZero Integer remainingQuota
) {}
