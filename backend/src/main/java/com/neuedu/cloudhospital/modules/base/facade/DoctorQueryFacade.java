package com.neuedu.cloudhospital.modules.base.facade;

import com.neuedu.cloudhospital.modules.base.service.DepartmentService;
import com.neuedu.cloudhospital.modules.base.service.DoctorService;
import com.neuedu.cloudhospital.modules.base.service.ScheduleService;
import com.neuedu.cloudhospital.shared.api.DoctorQueryApi;
import com.neuedu.cloudhospital.shared.dto.DepartmentDTO;
import com.neuedu.cloudhospital.shared.dto.DoctorDTO;
import com.neuedu.cloudhospital.shared.dto.ScheduleDTO;
import java.time.LocalDate;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * DoctorQueryApi 的唯一实现：一 → 各组。
 * 返回的是公开信息，余号为实时值，调用方不得缓存后当作可用号源。
 */
@Service
@Profile({"mysql", "test"})
public class DoctorQueryFacade implements DoctorQueryApi {

    private final DoctorService doctorService;
    private final DepartmentService departmentService;
    private final ScheduleService scheduleService;

    public DoctorQueryFacade(DoctorService doctorService, DepartmentService departmentService,
            ScheduleService scheduleService) {
        this.doctorService = doctorService;
        this.departmentService = departmentService;
        this.scheduleService = scheduleService;
    }

    @Override
    public DoctorDTO getDoctor(Long doctorId) {
        return doctorService.get(doctorId);
    }

    @Override
    public List<DepartmentDTO> listDepartments() {
        return departmentService.listAll();
    }

    @Override
    public List<ScheduleDTO> listSchedules(Long departmentId, LocalDate visitDate) {
        return scheduleService.listByDepartmentAndDate(departmentId, visitDate);
    }
}
