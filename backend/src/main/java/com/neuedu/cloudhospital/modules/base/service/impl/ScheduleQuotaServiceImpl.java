package com.neuedu.cloudhospital.modules.base.service.impl;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.modules.base.entity.BaseSchedule;
import com.neuedu.cloudhospital.modules.base.mapper.BaseScheduleMapper;
import com.neuedu.cloudhospital.modules.base.service.ScheduleQuotaService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 号源扣减与释放。两条 SQL 都带条件，因此并发抢最后一号时只有一条能更新成功，
 * 数据库层保证 0 ≤ remaining_quota ≤ quota，不依赖应用层加锁。
 */
@Service
@Profile({"mysql", "test"})
public class ScheduleQuotaServiceImpl implements ScheduleQuotaService {

    private final BaseScheduleMapper scheduleMapper;

    public ScheduleQuotaServiceImpl(BaseScheduleMapper scheduleMapper) {
        this.scheduleMapper = scheduleMapper;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public int reserve(Long scheduleId) {
        BaseSchedule schedule = requireSchedule(scheduleId);
        if (scheduleMapper.decreaseRemaining(scheduleId) == 0) {
            throw BizException.conflict("该排班号源已约满");
        }
        return currentRemaining(scheduleId, schedule.getQuota());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public int release(Long scheduleId) {
        BaseSchedule schedule = requireSchedule(scheduleId);
        if (scheduleMapper.increaseRemaining(scheduleId) == 0) {
            throw BizException.conflict("该排班已无占用号源可释放");
        }
        return currentRemaining(scheduleId, schedule.getQuota());
    }

    @Override
    public int remaining(Long scheduleId) {
        return requireSchedule(scheduleId).getRemainingQuota();
    }

    private int currentRemaining(Long scheduleId, int quota) {
        BaseSchedule latest = scheduleMapper.selectById(scheduleId);
        if (latest == null) {
            throw BizException.notFound("排班不存在");
        }
        int remaining = latest.getRemainingQuota();
        if (remaining < 0 || remaining > latest.getQuota() || latest.getQuota() != quota) {
            // 只做不变量自检，绝不掩盖数据被绕过接口修改的问题
            throw new IllegalStateException("号源不变量被破坏：scheduleId=" + scheduleId
                    + " quota=" + latest.getQuota() + " remaining=" + remaining);
        }
        return remaining;
    }

    private BaseSchedule requireSchedule(Long scheduleId) {
        BaseSchedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw BizException.notFound("排班不存在");
        }
        return schedule;
    }
}
