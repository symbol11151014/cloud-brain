package com.neuedu.cloudhospital.modules.base;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.common.util.PageQuery;
import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.modules.base.entity.BaseDoctor;
import com.neuedu.cloudhospital.modules.base.entity.BaseSchedule;
import com.neuedu.cloudhospital.modules.base.mapper.BaseDoctorMapper;
import com.neuedu.cloudhospital.modules.base.mapper.BaseScheduleMapper;
import com.neuedu.cloudhospital.modules.base.service.impl.ScheduleServiceImpl;
import com.neuedu.cloudhospital.shared.enums.VisitSlot;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** 排班发布：唯一时段、科室一致、号源容量约束。 */
class ScheduleServiceImplTest {

    private BaseScheduleMapper scheduleMapper;
    private BaseDoctorMapper doctorMapper;
    private ScheduleServiceImpl service;

    private final LocalDate visitDate = LocalDate.of(2027, 1, 5);

    @BeforeEach
    void setUp() {
        scheduleMapper = mock(BaseScheduleMapper.class);
        doctorMapper = mock(BaseDoctorMapper.class);
        service = new ScheduleServiceImpl(scheduleMapper, doctorMapper);
        BaseDoctor doctor = new BaseDoctor();
        doctor.setId(201L);
        doctor.setDepartmentId(301L);
        when(doctorMapper.selectById(201L)).thenReturn(doctor);
    }

    @Test
    void createPublishesFullQuota() {
        when(scheduleMapper.countByDoctorAndSlot(201L, visitDate, "MORNING")).thenReturn(0);

        var dto = service.create(new BaseCommands.NewSchedule(201L, 301L, visitDate, VisitSlot.MORNING, 10));

        ArgumentCaptor<BaseSchedule> captor = ArgumentCaptor.forClass(BaseSchedule.class);
        verify(scheduleMapper).insert(captor.capture());
        assertThat(captor.getValue().getRemainingQuota()).isEqualTo(10);
        assertThat(dto.remainingQuota()).isEqualTo(10);
        assertThat(dto.visitDate()).isEqualTo(visitDate);
    }

    @Test
    void duplicateDoctorDaySlotIsConflict() {
        when(scheduleMapper.countByDoctorAndSlot(201L, visitDate, "MORNING")).thenReturn(1);

        assertThatThrownBy(() -> service.create(
                new BaseCommands.NewSchedule(201L, 301L, visitDate, VisitSlot.MORNING, 10)))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    void doctorOfAnotherDepartmentCannotBeScheduled() {
        assertThatThrownBy(() -> service.create(
                new BaseCommands.NewSchedule(201L, 302L, visitDate, VisitSlot.MORNING, 10)))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.UNPROCESSABLE);
    }

    @Test
    void quotaLowerThanUsedIsRejected() {
        BaseSchedule current = new BaseSchedule();
        current.setId(401L);
        current.setQuota(10);
        current.setRemainingQuota(6);
        when(scheduleMapper.selectById(401L)).thenReturn(current);

        assertThatThrownBy(() -> service.updateQuota(401L, 3))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.UNPROCESSABLE);
    }

    @Test
    void concurrentQuotaChangeIsConflict() {
        BaseSchedule current = new BaseSchedule();
        current.setId(401L);
        current.setQuota(10);
        current.setRemainingQuota(6);
        when(scheduleMapper.selectById(401L)).thenReturn(current);
        when(scheduleMapper.updateQuota(401L, 12, 4)).thenReturn(0);

        assertThatThrownBy(() -> service.updateQuota(401L, 12))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    void quotaMustBePositive() {
        when(scheduleMapper.selectById(any())).thenReturn(null);

        assertThatThrownBy(() -> service.updateQuota(401L, 0))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.PARAM_INVALID);
    }

    @Test
    void pageHidesExpiredSlots() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        BaseSchedule expired = new BaseSchedule();
        expired.setId(405L);
        expired.setDoctorId(201L);
        expired.setDepartmentId(301L);
        expired.setVisitDate(yesterday);
        expired.setTimeSlot("MORNING");
        expired.setQuota(10);
        expired.setRemainingQuota(5);
        BaseSchedule future = new BaseSchedule();
        future.setId(401L);
        future.setDoctorId(201L);
        future.setDepartmentId(301L);
        future.setVisitDate(today.plusDays(1));
        future.setTimeSlot("MORNING");
        future.setQuota(10);
        future.setRemainingQuota(6);
        when(scheduleMapper.selectList(any())).thenReturn(List.of(expired, future));

        var page = service.page(today, 301L, null, new PageQuery(1, 20));

        // 过期排班不出现在结果里，total 也按过滤后的数量统计
        assertThat(page.total()).isEqualTo(1);
        assertThat(page.records()).extracting(dto -> dto.scheduleId()).containsExactly(401L);
    }

    @Test
    void listByDepartmentAndDateHidesExpiredSlots() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        BaseSchedule expired = new BaseSchedule();
        expired.setId(407L);
        expired.setDoctorId(205L);
        expired.setDepartmentId(303L);
        expired.setVisitDate(yesterday);
        expired.setTimeSlot("MORNING");
        expired.setQuota(6);
        expired.setRemainingQuota(3);
        when(scheduleMapper.selectList(any())).thenReturn(List.of(expired));

        assertThat(service.listByDepartmentAndDate(303L, yesterday)).isEmpty();
    }
}
