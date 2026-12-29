package com.neuedu.cloudhospital.modules.base;

import static org.assertj.core.api.Assertions.assertThat;

import com.neuedu.cloudhospital.modules.base.support.ScheduleTimeRule;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

/** 时段截止规则：日期边界、当天截止时刻边界、未知时段 fail-closed。 */
class ScheduleTimeRuleTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);

    @Test
    void yesterdayIsAlwaysExpired() {
        assertThat(ScheduleTimeRule.isExpired(TODAY.minusDays(1), "AFTERNOON", TODAY.atTime(1, 0))).isTrue();
    }

    @Test
    void tomorrowIsAlwaysBookable() {
        assertThat(ScheduleTimeRule.isBookable(TODAY.plusDays(1), "MORNING", TODAY.atTime(23, 59))).isTrue();
    }

    @Test
    void morningIsBookableBeforeDeadline() {
        assertThat(ScheduleTimeRule.isBookable(TODAY, "MORNING", TODAY.atTime(LocalTime.of(11, 29)))).isTrue();
    }

    @Test
    void morningIsExpiredAtDeadline() {
        // 11:30:00 整点即截止，避免“卡点”还能挂号
        assertThat(ScheduleTimeRule.isExpired(TODAY, "MORNING", TODAY.atTime(11, 30))).isTrue();
    }

    @Test
    void morningIsExpiredInTheAfternoon() {
        assertThat(ScheduleTimeRule.isExpired(TODAY, "MORNING", TODAY.atTime(15, 0))).isTrue();
    }

    @Test
    void afternoonIsStillBookableAtNoon() {
        assertThat(ScheduleTimeRule.isBookable(TODAY, "AFTERNOON", TODAY.atTime(12, 30))).isTrue();
    }

    @Test
    void afternoonExpiresAtItsOwnDeadline() {
        assertThat(ScheduleTimeRule.isExpired(TODAY, "AFTERNOON", TODAY.atTime(16, 30))).isTrue();
    }

    @Test
    void eveningUsesItsOwnDeadline() {
        assertThat(ScheduleTimeRule.isBookable(TODAY, "EVENING", TODAY.atTime(20, 0))).isTrue();
        assertThat(ScheduleTimeRule.isExpired(TODAY, "EVENING", TODAY.atTime(21, 0))).isTrue();
    }

    @Test
    void unknownSlotIsFailClosed() {
        assertThat(ScheduleTimeRule.isExpired(TODAY.plusDays(3), "NOON", TODAY.atTime(9, 0))).isTrue();
        assertThat(ScheduleTimeRule.isExpired(TODAY.plusDays(3), null, TODAY.atTime(9, 0))).isTrue();
        assertThat(ScheduleTimeRule.deadline(TODAY, "NOON")).isNull();
    }

    @Test
    void deadlineIsSlotSpecific() {
        assertThat(ScheduleTimeRule.deadline(TODAY, "MORNING")).isEqualTo(LocalDateTime.of(TODAY, LocalTime.of(11, 30)));
        assertThat(ScheduleTimeRule.deadline(TODAY, "afternoon"))
                .isEqualTo(LocalDateTime.of(TODAY, LocalTime.of(16, 30)));
    }
}
