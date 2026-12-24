package com.neuedu.cloudhospital.modules.base.service;

import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.common.util.PageQuery;
import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.shared.dto.DepartmentDTO;
import java.util.List;

/** 科室：对外分页查询，写能力供管理员用例与初始化调用。 */
public interface DepartmentService {

    PageResult<DepartmentDTO> page(PageQuery query);

    List<DepartmentDTO> listAll();

    DepartmentDTO create(BaseCommands.NewDepartment command);

    DepartmentDTO update(Long departmentId, BaseCommands.DepartmentUpdate command);
}
