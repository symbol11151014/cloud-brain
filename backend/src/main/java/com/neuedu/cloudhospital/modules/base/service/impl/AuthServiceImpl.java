package com.neuedu.cloudhospital.modules.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.modules.base.dto.LoginRequest;
import com.neuedu.cloudhospital.modules.base.entity.SysUser;
import com.neuedu.cloudhospital.modules.base.mapper.BaseDoctorMapper;
import com.neuedu.cloudhospital.modules.base.mapper.BasePatientMapper;
import com.neuedu.cloudhospital.modules.base.mapper.SysRoleMapper;
import com.neuedu.cloudhospital.modules.base.mapper.SysUserMapper;
import com.neuedu.cloudhospital.modules.base.service.AuthService;
import com.neuedu.cloudhospital.modules.base.vo.LoginResult;
import com.neuedu.cloudhospital.security.CurrentUsers;
import com.neuedu.cloudhospital.security.JwtTokenService;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.enums.Role;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 统一登录。账号、角色、关联编号全部来自数据库；令牌只携带服务端判定的结果。
 */
@Service
@Profile({"mysql", "test"})
public class AuthServiceImpl implements AuthService {

    /** 账号不存在时也执行一次摘要比对，避免通过响应时间判断账号是否存在。 */
    private static final String DUMMY_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final BasePatientMapper patientMapper;
    private final BaseDoctorMapper doctorMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService tokenService;

    public AuthServiceImpl(SysUserMapper userMapper, SysRoleMapper roleMapper, BasePatientMapper patientMapper,
            BaseDoctorMapper doctorMapper, PasswordEncoder passwordEncoder, JwtTokenService tokenService) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.patientMapper = patientMapper;
        this.doctorMapper = doctorMapper;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Override
    public LoginResult login(LoginRequest request) {
        String username = request.username().trim();
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
        if (user == null) {
            passwordEncoder.matches(request.password(), DUMMY_HASH);
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        CurrentUserDTO current = resolveRole(user.getId());
        return new LoginResult(tokenService.issue(current), (int) tokenService.ttlSeconds(), current);
    }

    @Override
    public CurrentUserDTO currentUser() {
        CurrentUserDTO principal = CurrentUsers.current();
        SysUser user = userMapper.selectById(principal.userId());
        if (user == null) {
            throw BizException.notFound("账号不存在");
        }
        if (!user.isEnabled()) {
            throw BizException.unauthorized();
        }
        return new CurrentUserDTO(principal.userId(), principal.role(), principal.patientId(), principal.doctorId());
    }

    /**
     * 依据 sys_user_role 与档案表判定唯一当前角色。
     * 契约只有 PATIENT / DOCTOR，账号缺少对应档案时不允许登录，避免签发出没有归属的令牌。
     */
    private CurrentUserDTO resolveRole(Long userId) {
        List<String> codes = roleMapper.selectCodesByUserId(userId);
        if (codes.contains(Role.PATIENT.name())) {
            Long patientId = patientMapper.selectIdByUserId(userId);
            if (patientId != null) {
                return new CurrentUserDTO(userId, Role.PATIENT, patientId, null);
            }
        }
        if (codes.contains(Role.DOCTOR.name())) {
            Long doctorId = doctorMapper.selectIdByUserId(userId);
            if (doctorId != null) {
                return new CurrentUserDTO(userId, Role.DOCTOR, null, doctorId);
            }
        }
        throw BizException.unprocessable("账号缺少患者或医生资料，无法登录");
    }
}
