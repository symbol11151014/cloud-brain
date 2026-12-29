package com.neuedu.cloudhospital.modules.base.support;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;

/**
 * 时段与挂号截止规则的唯一判定口径，查询端（GET /schedules、DoctorQueryApi）与扣号端
 * （ScheduleQuotaService.reserve）共用，避免出现“查得到但约不上”或“约得上但已过期”两套标准。
 *
 * <p>门诊时段与截止时间（截止后当天该时段不再展示、也不再接受挂号）：
 * <ul>
 *   <li>MORNING   08:00-12:00，挂号截止 11:30</li>
 *   <li>AFTERNOON 13:30-17:00，挂号截止 16:30</li>
 *   <li>EVENING   18:00-21:00，挂号截止 20:30</li>
 * </ul>
 *
 * <p>未知时段一律按“已过期”处理（fail-closed）：脏数据不能被当成可约号源放给患者。
 * 日期早于今天一律过期，晚于今天一律未过期，只有当天需要比时间。
 */
public final class ScheduleTimeRule {

    /** 上午挂号截止时间。 */
    public static final LocalTime MORNING_DEADLINE = LocalTime.of(11, 30);
    /** 下午挂号截止时间。 */
    public static final LocalTime AFTERNOON_DEADLINE = LocalTime.of(16, 30);
    /** 晚间挂号截止时间。 */
    public static final LocalTime EVENING_DEADLINE = LocalTime.of(20, 30);

    private static final Map<String, LocalTime> DEADLINES = Map.of(
            "MORNING", MORNING_DEADLINE,
            "AFTERNOON", AFTERNOON_DEADLINE,
            "EVENING", EVENING_DEADLINE);

    private ScheduleTimeRule() {
    }

    /** 时段挂号截止时刻；时段未知返回 null。 */
    public static LocalDateTime deadline(LocalDate visitDate, String timeSlot) {
        LocalTime deadline = deadlineOf(timeSlot);
        return visitDate == null || deadline == null ? null : visitDate.atTime(deadline);
    }

    /**
     * 该排班在当前时刻是否已过期（不可查询、不可挂号）。
     * 日期或时段缺失、时段不认识，一律视为过期。
     */
    public static boolean isExpired(LocalDate visitDate, String timeSlot, LocalDateTime now) {
        LocalTime deadline = deadlineOf(timeSlot);
        if (visitDate == null || deadline == null || now == null) {
            return true;
        }
        LocalDate today = now.toLocalDate();
        if (visitDate.isBefore(today)) {
            return true;
        }
        if (visitDate.isAfter(today)) {
            return false;
        }
        // 当天：到达截止时刻即不可约（11:30:00 整点算过期）
        return !now.toLocalTime().isBefore(deadline);
    }

    /** 该排班在当前时刻是否仍可预约；与 isExpired 互为反义，便于调用方表达意图。 */
    public static boolean isBookable(LocalDate visitDate, String timeSlot, LocalDateTime now) {
        return !isExpired(visitDate, timeSlot, now);
    }

    private static LocalTime deadlineOf(String timeSlot) {
        return timeSlot == null ? null : DEADLINES.get(timeSlot.trim().toUpperCase());
    }
}
