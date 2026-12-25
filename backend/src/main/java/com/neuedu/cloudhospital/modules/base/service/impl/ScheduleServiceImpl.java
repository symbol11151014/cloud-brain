package com.neuedu.cloudhospital.modules.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.common.util.PageQuery;
import com.neuedu.cloudhospital.modules.base.converter.BaseConverter;
import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.modules.base.entity.BaseDoctor;
import com.neuedu.cloudhospital.modules.base.entity.BaseSchedule;
import com.neuedu.cloudhospital.modules.base.mapper.BaseDoctorMapper;
import com.neuedu.cloudhospital.modules.base.mapper.BaseScheduleMapper;
import com.neuedu.cloudhospital.modules.base.service.ScheduleService;
import com.neuedu.cloudhospital.modules.base.support.ScheduleTimeRule;
import com.neuedu.cloudhospital.shared.dto.ScheduleDTO;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 排班查询与发布。余号是实时值，只能由 ScheduleQuotaService 的条件更新改变。 */
@Service
@Profile({"mysql", "test"})
public class ScheduleServiceImpl implements ScheduleService {

    private static final int FACADE_LIMIT = 200;

    /** 列表查询的内存扫描上限：演示库排班是百条量级，一次取回再按时间过滤即可。 */
    private static final int SCAN_LIMIT = 500;

    private final BaseScheduleMapper scheduleMapper;
    private final BaseDoctorMapper doctorMapper;

    public ScheduleServiceImpl(BaseScheduleMapper scheduleMapper, BaseDoctorMapper doctorMapper) {
        this.scheduleMapper = scheduleMapper;
        this.doctorMapper = doctorMapper;
    }

    @Override
    public PageResult<ScheduleDTO> page(LocalDate visitDate, Long departmentId, Long doctorId, PageQuery query) {
        // 过期判断依赖应用时钟（库与应用的时区可能不同），因此不在 SQL 里拼时间条件，
        // 而是取候选后在内存中按 ScheduleTimeRule 过滤，再按页码切片，保证 total 与 records 一致。
        LocalDateTime now = LocalDateTime.now();
        List<ScheduleDTO> bookable = scheduleMapper.selectList(
                        Wrappers.<BaseSchedule>lambdaQuery()
                                .eq(BaseSchedule::getVisitDate, visitDate)
                                .eq(BaseSchedule::getDepartmentId, departmentId)
                                .eq(doctorId != null, BaseSchedule::getDoctorId, doctorId)
                                .orderByAsc(BaseSchedule::getDoctorId)
                                .orderByAsc(BaseSchedule::getTimeSlot)
                                .orderByAsc(BaseSchedule::getId)
                                .last("LIMIT " + SCAN_LIMIT))
                .stream()
                .filter(schedule -> ScheduleTimeRule.isBookable(schedule.getVisitDate(), schedule.getTimeSlot(), now))
                .map(BaseConverter::toSchedule)
                .toList();
        int from = (int) Math.min(query.offset(), bookable.size());
        int to = Math.min(from + query.pageSize(), bookable.size());
        return ApiResponses.page(bookable.subList(from, to), bookable.size(), query.pageNum(), query.pageSize());
    }

    @Override
    public List<ScheduleDTO> listByDepartmentAndDate(Long departmentId, LocalDate visitDate) {
        if (departmentId == null || visitDate == null) {
            throw BizException.paramInvalid("departmentId 与 visitDate 均不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        return scheduleMapper.selectList(
                        Wrappers.<BaseSchedule>lambdaQuery()
                                .eq(BaseSchedule::getDepartmentId, departmentId)
                                .eq(BaseSchedule::getVisitDate, visitDate)
                                .orderByAsc(BaseSchedule::getTimeSlot)
                                .orderByAsc(BaseSchedule::getDoctorId)
                                .last("LIMIT " + FACADE_LIMIT))
                .stream()
                // 推荐端同样不展示已过期号源，避免 AI 把“约不上”的班次推荐给患者
                .filter(schedule -> ScheduleTimeRule.isBookable(schedule.getVisitDate(), schedule.getTimeSlot(), now))
                .map(BaseConverter::toSchedule)
                .toList();
    }

    @Override
    public ScheduleDTO get(Long scheduleId) {
        return BaseConverter.toSchedule(requireSchedule(scheduleId));
    }

    @Override
    @Transactional
    public ScheduleDTO create(BaseCommands.NewSchedule command) {
        if (command.visitDate() == null) {
            throw BizException.paramInvalid("出诊日期不能为空");
        }
        if (command.timeSlot() == null) {
            throw BizException.paramInvalid("时段不能为空");
        }
        if (command.quota() < 1 || command.quota() > 999) {
            throw BizException.paramInvalid("总号源取值范围为 1 到 999");
        }
        BaseDoctor doctor = command.doctorId() == null ? null : doctorMapper.selectById(command.doctorId());
        if (doctor == null) {
            throw BizException.notFound("医生不存在");
        }
        if (command.departmentId() == null || !command.departmentId().equals(doctor.getDepartmentId())) {
            throw BizException.unprocessable("医生不属于该科室，不能发布该排班");
        }
        if (scheduleMapper.countByDoctorAndSlot(command.doctorId(), command.visitDate(),
                command.timeSlot().name()) > 0) {
            throw BizException.conflict("同一医生同一天同一时段已有排班");
        }
        BaseSchedule entity = new BaseSchedule();
        entity.setDoctorId(command.doctorId());
        entity.setDepartmentId(command.departmentId());
        entity.setVisitDate(command.visitDate());
        entity.setTimeSlot(command.timeSlot().name());
        entity.setQuota(command.quota());
        entity.setRemainingQuota(command.quota());
        scheduleMapper.insert(entity);
        return BaseConverter.toSchedule(entity);
    }

    @Override
    @Transactional
    public ScheduleDTO updateQuota(Long scheduleId, int quota) {
        if (quota < 1 || quota > 999) {
            throw BizException.paramInvalid("总号源取值范围为 1 到 999");
        }
        BaseSchedule schedule = requireSchedule(scheduleId);
        int used = schedule.getQuota() - schedule.getRemainingQuota();
        if (quota < used) {
            throw BizException.unprocessable("已占用号源 " + used + " 个，新总号源不能小于已占用数");
        }
        int updated = scheduleMapper.updateQuota(scheduleId, quota, used);
        if (updated == 0) {
            throw BizException.conflict("号源已被并发修改，请重新读取后再调整");
        }
        return get(scheduleId);
    }

    private BaseSchedule requireSchedule(Long scheduleId) {
        BaseSchedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw BizException.notFound("排班不存在");
        }
        return schedule;
    }
}
