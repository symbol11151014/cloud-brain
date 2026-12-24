package com.neuedu.cloudhospital.modules.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.common.util.PageQuery;
import com.neuedu.cloudhospital.modules.base.converter.BaseConverter;
import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.modules.base.entity.BaseDepartment;
import com.neuedu.cloudhospital.modules.base.mapper.BaseDepartmentMapper;
import com.neuedu.cloudhospital.modules.base.service.DepartmentService;
import com.neuedu.cloudhospital.shared.dto.DepartmentDTO;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 科室查询与维护。列表只返回已建科室，顺序按编号升序，保证三组分页结果稳定。 */
@Service
@Profile({"mysql", "test"})
public class DepartmentServiceImpl implements DepartmentService {

    private final BaseDepartmentMapper departmentMapper;

    public DepartmentServiceImpl(BaseDepartmentMapper departmentMapper) {
        this.departmentMapper = departmentMapper;
    }

    @Override
    public PageResult<DepartmentDTO> page(PageQuery query) {
        Long total = departmentMapper.selectCount(Wrappers.<BaseDepartment>lambdaQuery());
        long count = total == null ? 0L : total;
        if (count == 0) {
            return ApiResponses.page(List.of(), 0, query.pageNum(), query.pageSize());
        }
        List<DepartmentDTO> records = departmentMapper.selectList(
                        Wrappers.<BaseDepartment>lambdaQuery()
                                .orderByAsc(BaseDepartment::getId)
                                .last(query.limitClause()))
                .stream().map(BaseConverter::toDepartment).toList();
        return ApiResponses.page(records, count, query.pageNum(), query.pageSize());
    }

    @Override
    public List<DepartmentDTO> listAll() {
        return departmentMapper.selectList(
                        Wrappers.<BaseDepartment>lambdaQuery().orderByAsc(BaseDepartment::getId))
                .stream().map(BaseConverter::toDepartment).toList();
    }

    @Override
    @Transactional
    public DepartmentDTO create(BaseCommands.NewDepartment command) {
        validate(command.code(), command.name(), command.description());
        Long exists = departmentMapper.selectCount(
                Wrappers.<BaseDepartment>lambdaQuery().eq(BaseDepartment::getCode, command.code().trim()));
        if (exists != null && exists > 0) {
            throw BizException.conflict("科室编码已存在");
        }
        BaseDepartment entity = new BaseDepartment();
        entity.setCode(command.code().trim());
        entity.setName(command.name().trim());
        entity.setDescription(command.description().trim());
        departmentMapper.insert(entity);
        return BaseConverter.toDepartment(entity);
    }

    @Override
    @Transactional
    public DepartmentDTO update(Long departmentId, BaseCommands.DepartmentUpdate command) {
        BaseDepartment current = departmentMapper.selectById(departmentId);
        if (current == null) {
            throw BizException.notFound("科室不存在");
        }
        String name = command.name() == null ? current.getName() : command.name().trim();
        String description = command.description() == null ? current.getDescription() : command.description().trim();
        validate(current.getCode(), name, description);
        BaseDepartment patch = new BaseDepartment();
        patch.setId(departmentId);
        patch.setName(name);
        patch.setDescription(description);
        departmentMapper.updateById(patch);
        return BaseConverter.toDepartment(departmentMapper.selectById(departmentId));
    }

    private void validate(String code, String name, String description) {
        if (code == null || code.isBlank() || code.length() > 64) {
            throw BizException.paramInvalid("科室编码不能为空且长度不能超过 64");
        }
        if (name == null || name.isBlank() || name.length() > 64) {
            throw BizException.paramInvalid("科室名称不能为空且长度不能超过 64");
        }
        if (description == null || description.isBlank()) {
            throw BizException.paramInvalid("科室简介不能为空");
        }
    }
}
