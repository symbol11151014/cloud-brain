package com.neuedu.cloudhospital.modules.base.controller;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.common.util.Ids;
import com.neuedu.cloudhospital.common.util.PageQuery;
import com.neuedu.cloudhospital.modules.base.service.DoctorService;
import com.neuedu.cloudhospital.shared.dto.DoctorDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 契约：GET /doctors（按科室筛选）与 GET /doctors/{id}（公开信息）。 */
@RestController
@Profile({"mysql", "test"})
public class DoctorController {

    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping("/api/v1/doctors")
    public ApiResponse<PageResult<DoctorDTO>> list(
            @RequestParam(value = "departmentId", required = false) String departmentId,
            @RequestParam(value = "pageNum", required = false) Integer pageNum,
            @RequestParam(value = "pageSize", required = false) Integer pageSize) {
        Long parsed = Ids.parseOptional(departmentId, "科室编号");
        return ApiResponses.ok(doctorService.page(parsed, PageQuery.of(pageNum, pageSize)));
    }

    @GetMapping("/api/v1/doctors/{id}")
    public ApiResponse<DoctorDTO> detail(@PathVariable("id") String id) {
        return ApiResponses.ok(doctorService.get(Ids.parse(id, "医生编号")));
    }
}
