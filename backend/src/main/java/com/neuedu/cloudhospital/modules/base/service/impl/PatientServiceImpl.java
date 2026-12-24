package com.neuedu.cloudhospital.modules.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.modules.base.converter.BaseConverter;
import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.modules.base.entity.BasePatient;
import com.neuedu.cloudhospital.modules.base.entity.SysUser;
import com.neuedu.cloudhospital.modules.base.mapper.BasePatientMapper;
import com.neuedu.cloudhospital.modules.base.mapper.SysUserMapper;
import com.neuedu.cloudhospital.modules.base.service.PatientService;
import com.neuedu.cloudhospital.security.CurrentUsers;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.dto.PatientDTO;
import com.neuedu.cloudhospital.shared.enums.Gender;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 患者档案读写。读接口按“本人或接诊医生”判定，写接口只供模块内与管理用例调用。 */
@Service
@Profile({"mysql", "test"})
public class PatientServiceImpl implements PatientService {

    private static final int NAME_MAX = 64;
    private static final int MR_NO_MAX = 64;

    private final BasePatientMapper patientMapper;
    private final SysUserMapper userMapper;
    private final PatientAccessGuard accessGuard;

    public PatientServiceImpl(BasePatientMapper patientMapper, SysUserMapper userMapper,
            PatientAccessGuard accessGuard) {
        this.patientMapper = patientMapper;
        this.userMapper = userMapper;
        this.accessGuard = accessGuard;
    }

    @Override
    public PatientDTO detail(Long patientId, CurrentUserDTO caller) {
        BasePatient patient = requirePatient(patientId);
        if (CurrentUsers.isPatient(caller)) {
            if (!patientId.equals(caller.patientId())) {
                throw BizException.forbidden("只能查看本人档案");
            }
        } else if (!accessGuard.doctorHasRelation(caller.doctorId(), patientId)) {
            throw BizException.forbidden("无接诊关系，不能查看该患者档案");
        }
        return BaseConverter.toPatient(patient);
    }

    @Override
    public PatientDTO getForInternal(Long patientId) {
        CurrentUserDTO caller = CurrentUsers.currentOrNull();
        if (caller == null) {
            return BaseConverter.toPatient(requirePatient(patientId));
        }
        return detail(patientId, caller);
    }

    @Override
    @Transactional
    public PatientDTO create(BaseCommands.NewPatient command) {
        validateProfile(command.name(), command.gender(), command.birthDate());
        if (command.medicalRecordNo() == null || command.medicalRecordNo().isBlank()
                || command.medicalRecordNo().length() > MR_NO_MAX) {
            throw BizException.paramInvalid("medicalRecordNo 不能为空且长度不能超过 " + MR_NO_MAX);
        }
        SysUser user = userMapper.selectById(command.userId());
        if (user == null) {
            throw BizException.notFound("账号不存在");
        }
        if (patientMapper.selectIdByUserId(command.userId()) != null) {
            throw BizException.conflict("该账号已绑定患者档案");
        }
        if (patientMapper.countByMedicalRecordNo(command.medicalRecordNo()) > 0) {
            throw BizException.conflict("病历号已存在");
        }
        BasePatient entity = new BasePatient();
        entity.setUserId(command.userId());
        entity.setMedicalRecordNo(command.medicalRecordNo().trim());
        entity.setName(command.name().trim());
        entity.setGender(command.gender().name());
        entity.setBirthDate(command.birthDate());
        patientMapper.insert(entity);
        return BaseConverter.toPatient(entity);
    }

    @Override
    @Transactional
    public PatientDTO update(Long patientId, BaseCommands.PatientUpdate command) {
        validateProfile(command.name(), command.gender(), command.birthDate());
        BasePatient patient = requirePatient(patientId);
        BasePatient patch = new BasePatient();
        patch.setId(patient.getId());
        patch.setName(command.name().trim());
        patch.setGender(command.gender().name());
        patch.setBirthDate(command.birthDate());
        patientMapper.updateById(patch);
        return BaseConverter.toPatient(requirePatient(patientId));
    }

    private BasePatient requirePatient(Long patientId) {
        BasePatient patient = patientMapper.selectById(patientId);
        if (patient == null) {
            throw BizException.notFound("患者不存在");
        }
        return patient;
    }

    private void validateProfile(String name, Gender gender, java.time.LocalDate birthDate) {
        if (name == null || name.isBlank() || name.length() > NAME_MAX) {
            throw BizException.paramInvalid("姓名不能为空且长度不能超过 " + NAME_MAX);
        }
        if (gender == null) {
            throw BizException.paramInvalid("性别不能为空");
        }
        if (birthDate == null || birthDate.isAfter(java.time.LocalDate.now())) {
            throw BizException.paramInvalid("出生日期不能为空且不能晚于今天");
        }
    }

    /** 供数据初始化用例使用，避免各脚本重复拼 SQL。 */
    public BasePatient findByUserId(Long userId) {
        return patientMapper.selectOne(Wrappers.<BasePatient>lambdaQuery().eq(BasePatient::getUserId, userId));
    }
}
