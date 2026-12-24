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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 统一登录。账号、角色、关联编号全部来自数据库；令牌只携带服务端判定的结果。
 *
 * <p>日志约定：成功记一条 info（账号、角色、两个关联编号），失败按原因记 warn
 * （账号不存在 / 口令错误或被停用 / 缺少档案无法判定角色）。任何分支都不记录口令、
 * 口令摘要与令牌原文，避免日志成为凭据泄漏渠道。
 */
@Service
@Profile({"mysql", "test"})
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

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
            log.warn("登录失败：账号不存在 username={}", username);
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        if (!user.isEnabled()) {
            log.warn("登录失败：账号已停用 userId={} username={}", user.getId(), username);
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            log.warn("登录失败：口令错误 userId={} username={}", user.getId(), username);
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        CurrentUserDTO current = resolveRole(user.getId());
        LoginResult result = new LoginResult(tokenService.issue(current), (int) tokenService.ttlSeconds(), current);
        log.info("登录成功 userId={} username={} role={} patientId={} doctorId={}",
                current.userId(), username, current.role(), current.patientId(), current.doctorId());
        return result;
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
        log.warn("登录失败：账号缺少患者或医生档案，无法判定角色 userId={} roles={}", userId, codes);
        throw BizException.unprocessable("账号缺少患者或医生资料，无法登录");
    }
}