package com.neuedu.cloudhospital.shared.api;

import com.neuedu.cloudhospital.shared.dto.DoctorDTO;
import java.util.List;
import com.neuedu.cloudhospital.shared.dto.DepartmentDTO;
import com.neuedu.cloudhospital.shared.dto.ScheduleDTO;

/** 由提供方在模块 facade 中实现，调用身份来自受信上下文。 */
public interface DoctorQueryApi {
    DoctorDTO getDoctor(Long doctorId);
    List<DepartmentDTO> listDepartments();
    List<ScheduleDTO> listSchedules(Long departmentId, java.time.LocalDate visitDate);
}
