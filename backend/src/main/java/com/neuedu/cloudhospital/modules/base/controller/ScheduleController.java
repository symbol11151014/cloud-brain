package com.neuedu.cloudhospital.modules.base.controller;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.common.util.Ids;
import com.neuedu.cloudhospital.common.util.PageQuery;
import com.neuedu.cloudhospital.modules.base.service.ScheduleService;
import com.neuedu.cloudhospital.shared.dto.ScheduleDTO;
import java.time.LocalDate;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 契约：GET /schedules，visitDate 与 departmentId 必填，余号以挂号事务为准。 */
@RestController
@Profile({"mysql", "test"})
public class ScheduleController {

    private final ScheduleService scheduleService;

    public ScheduleController(ScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @GetMapping("/api/v1/schedules")
    public ApiResponse<PageResult<ScheduleDTO>> list(
            @RequestParam("visitDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate visitDate,
            @RequestParam("departmentId") String departmentId,
            @RequestParam(value = "doctorId", required = false) String doctorId,
            @RequestParam(value = "pageNum", required = false) Integer pageNum,
            @RequestParam(value = "pageSize", required = false) Integer pageSize) {
        Long department = Ids.parse(departmentId, "科室编号");
        Long doctor = Ids.parseOptional(doctorId, "医生编号");
        return ApiResponses.ok(
                scheduleService.page(visitDate, department, doctor, PageQuery.of(pageNum, pageSize)));
    }
}
