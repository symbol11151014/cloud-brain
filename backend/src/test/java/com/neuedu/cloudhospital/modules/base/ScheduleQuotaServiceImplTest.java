package com.neuedu.cloudhospital.modules.base;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.modules.base.entity.BaseSchedule;
import com.neuedu.cloudhospital.modules.base.mapper.BaseScheduleMapper;
import com.neuedu.cloudhospital.modules.base.service.impl.ScheduleQuotaServiceImpl;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 号源扣减与释放：条件更新成功 / 满号 / 释放越界 / 不变量自检。 */
class ScheduleQuotaServiceImplTest {

    private BaseScheduleMapper mapper;
    private ScheduleQuotaServiceImpl service;

    @BeforeEach
    void setUp() {
        mapper = mock(BaseScheduleMapper.class);
        service = new ScheduleQuotaServiceImpl(mapper);
    }

    @Test
    void reserveDecrementsAndReturnsRemaining() {
        when(mapper.selectById(403L)).thenReturn(schedule(3, 1), schedule(3, 0));
        when(mapper.decreaseRemaining(403L)).thenReturn(1);

        assertThat(service.reserve(403L)).isZero();
    }

    @Test
    void reserveOnFullSlotIsConflict() {
        when(mapper.selectById(402L)).thenReturn(schedule(5, 0));
        when(mapper.decreaseRemaining(402L)).thenReturn(0);

        assertThatThrownBy(() -> service.reserve(402L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("约满")
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    void reserveOnMissingScheduleIsNotFound() {
        when(mapper.selectById(999L)).thenReturn(null);

        assertThatThrownBy(() -> service.reserve(999L))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void releaseRestoresOneSlot() {
        when(mapper.selectById(401L)).thenReturn(schedule(10, 6), schedule(10, 7));
        when(mapper.increaseRemaining(401L)).thenReturn(1);

        assertThat(service.release(401L)).isEqualTo(7);
    }

    @Test
    void releaseWithoutOccupiedSlotIsConflict() {
        when(mapper.selectById(404L)).thenReturn(schedule(8, 8));
        when(mapper.increaseRemaining(404L)).thenReturn(0);

        assertThatThrownBy(() -> service.release(404L))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    void reserveOnExpiredSlotIsUnprocessable() {
        BaseSchedule expired = schedule(10, 3);
        expired.setVisitDate(LocalDate.now().minusDays(1));
        when(mapper.selectById(405L)).thenReturn(expired);

        assertThatThrownBy(() -> service.reserve(405L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("截止")
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.UNPROCESSABLE);
    }

    @Test
    void brokenInvariantIsNotSwallowed() {
        when(mapper.selectById(401L)).thenReturn(schedule(10, 6), schedule(10, 11));
        when(mapper.decreaseRemaining(401L)).thenReturn(1);

        assertThatThrownBy(() -> service.reserve(401L)).isInstanceOf(IllegalStateException.class);
    }

    private BaseSchedule schedule(int quota, int remaining) {
        BaseSchedule entity = new BaseSchedule();
        entity.setId(401L);
        entity.setDoctorId(201L);
        entity.setDepartmentId(301L);
        entity.setQuota(quota);
        entity.setRemainingQuota(remaining);
        entity.setTimeSlot("MORNING");
        // 默认给未来日期，保证既有用例不受“时段已截止”规则影响；过期场景单独构造
        entity.setVisitDate(LocalDate.now().plusDays(1));
        return entity;
    }
}
