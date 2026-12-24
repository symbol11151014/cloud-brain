package com.neuedu.cloudhospital.modules.base.service;

import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.common.util.PageQuery;
import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.shared.dto.DoctorDTO;

/** 医生：按科室筛选的公开信息查询，写能力供管理员用例与初始化调用。 */
public interface DoctorService {

    PageResult<DoctorDTO> page(Long departmentId, PageQuery query);

    DoctorDTO get(Long doctorId);

    DoctorDTO create(BaseCommands.NewDoctor command);

    DoctorDTO update(Long doctorId, BaseCommands.DoctorUpdate command);
}
