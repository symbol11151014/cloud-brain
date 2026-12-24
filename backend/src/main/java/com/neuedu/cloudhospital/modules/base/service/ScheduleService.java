package com.neuedu.cloudhospital.modules.base.service;

import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.common.util.PageQuery;
import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.shared.dto.ScheduleDTO;
import java.time.LocalDate;
import java.util.List;

/** 排班：按日期与科室检索余号，写能力供排班发布用例调用。 */
public interface ScheduleService {

    PageResult<ScheduleDTO> page(LocalDate visitDate, Long departmentId, Long doctorId, PageQuery query);

    /** 供 DoctorQueryApi 使用，不分页，按日期与时段排序，上限 200 条。 */
    List<ScheduleDTO> listByDepartmentAndDate(Long departmentId, LocalDate visitDate);

    ScheduleDTO get(Long scheduleId);

    ScheduleDTO create(BaseCommands.NewSchedule command);

    /** 调整总号源，已占用号源不变，剩余号源按新总号源重算。 */
    ScheduleDTO updateQuota(Long scheduleId, int quota);
}
