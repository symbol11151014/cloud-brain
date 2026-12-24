package com.neuedu.cloudhospital.modules.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.common.util.PageQuery;
import com.neuedu.cloudhospital.modules.base.converter.BaseConverter;
import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.modules.base.entity.BaseDepartment;
import com.neuedu.cloudhospital.modules.base.entity.BaseDoctor;
import com.neuedu.cloudhospital.modules.base.entity.SysUser;
import com.neuedu.cloudhospital.modules.base.mapper.BaseDepartmentMapper;
import com.neuedu.cloudhospital.modules.base.mapper.BaseDoctorMapper;
import com.neuedu.cloudhospital.modules.base.mapper.SysUserMapper;
import com.neuedu.cloudhospital.modules.base.service.DoctorService;
import com.neuedu.cloudhospital.shared.dto.DoctorDTO;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 医生查询与维护。科室不存在时建档返回 404，查询不存在的科室返回空页。 */
@Service
@Profile({"mysql", "test"})
public class DoctorServiceImpl implements DoctorService {

    private final BaseDoctorMapper doctorMapper;
    private final BaseDepartmentMapper departmentMapper;
    private final SysUserMapper userMapper;

    public DoctorServiceImpl(BaseDoctorMapper doctorMapper, BaseDepartmentMapper departmentMapper,
            SysUserMapper userMapper) {
        this.doctorMapper = doctorMapper;
        this.departmentMapper = departmentMapper;
        this.userMapper = userMapper;
    }

    @Override
    public PageResult<DoctorDTO> page(Long departmentId, PageQuery query) {
        Long total = doctorMapper.selectCount(Wrappers.<BaseDoctor>lambdaQuery()
                .eq(departmentId != null, BaseDoctor::getDepartmentId, departmentId));
        long count = total == null ? 0L : total;
        if (count == 0) {
            return ApiResponses.page(List.of(), 0, query.pageNum(), query.pageSize());
        }
        List<DoctorDTO> records = doctorMapper.selectList(
                        Wrappers.<BaseDoctor>lambdaQuery()
                                .eq(departmentId != null, BaseDoctor::getDepartmentId, departmentId)
                                .orderByAsc(BaseDoctor::getId)
                                .last(query.limitClause()))
                .stream().map(BaseConverter::toDoctor).toList();
        return ApiResponses.page(records, count, query.pageNum(), query.pageSize());
    }

    @Override
    public DoctorDTO get(Long doctorId) {
        BaseDoctor doctor = doctorMapper.selectById(doctorId);
        if (doctor == null) {
            throw BizException.notFound("医生不存在");
        }
        return BaseConverter.toDoctor(doctor);
    }

    @Override
    @Transactional
    public DoctorDTO create(BaseCommands.NewDoctor command) {
        SysUser user = command.userId() == null ? null : userMapper.selectById(command.userId());
        if (command.userId() == null || user == null) {
            throw BizException.notFound("账号不存在");
        }
        if (doctorMapper.selectIdByUserId(command.userId()) != null) {
            throw BizException.conflict("该账号已绑定医生档案");
        }
        requireDepartment(command.departmentId());
        validate(command.name(), command.title(), command.specialty());
        BaseDoctor entity = new BaseDoctor();
        entity.setUserId(command.userId());
        entity.setDepartmentId(command.departmentId());
        entity.setName(command.name().trim());
        entity.setTitle(command.title().trim());
        entity.setSpecialty(command.specialty().trim());
        doctorMapper.insert(entity);
        return BaseConverter.toDoctor(entity);
    }

    @Override
    @Transactional
    public DoctorDTO update(Long doctorId, BaseCommands.DoctorUpdate command) {
        BaseDoctor current = doctorMapper.selectById(doctorId);
        if (current == null) {
            throw BizException.notFound("医生不存在");
        }
        Long departmentId = command.departmentId() == null ? current.getDepartmentId() : command.departmentId();
        requireDepartment(departmentId);
        String name = command.name() == null ? current.getName() : command.name().trim();
        String title = command.title() == null ? current.getTitle() : command.title().trim();
        String specialty = command.specialty() == null ? current.getSpecialty() : command.specialty().trim();
        validate(name, title, specialty);
        BaseDoctor patch = new BaseDoctor();
        patch.setId(doctorId);
        patch.setDepartmentId(departmentId);
        patch.setName(name);
        patch.setTitle(title);
        patch.setSpecialty(specialty);
        doctorMapper.updateById(patch);
        return BaseConverter.toDoctor(doctorMapper.selectById(doctorId));
    }

    private void requireDepartment(Long departmentId) {
        if (departmentId == null || departmentMapper.selectById(departmentId) == null) {
            throw BizException.notFound("科室不存在");
        }
    }

    private void validate(String name, String title, String specialty) {
        if (name == null || name.isBlank() || name.length() > 64) {
            throw BizException.paramInvalid("医生姓名不能为空且长度不能超过 64");
        }
        if (title == null || title.isBlank() || title.length() > 64) {
            throw BizException.paramInvalid("职称不能为空且长度不能超过 64");
        }
        if (specialty == null || specialty.isBlank() || specialty.length() > 255) {
            throw BizException.paramInvalid("擅长方向不能为空且长度不能超过 255");
        }
    }
}
