package com.neuedu.cloudhospital.modules.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.modules.base.entity.SysUser;
import com.neuedu.cloudhospital.modules.base.entity.SysUserRole;
import com.neuedu.cloudhospital.modules.base.mapper.SysRoleMapper;
import com.neuedu.cloudhospital.modules.base.mapper.SysUserMapper;
import com.neuedu.cloudhospital.modules.base.mapper.SysUserRoleMapper;
import com.neuedu.cloudhospital.modules.base.service.AccountService;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 账号管理。口令只以 BCrypt 摘要落库，接口与日志都不回显。 */
@Service
@Profile({"mysql", "test"})
public class AccountServiceImpl implements AccountService {

    private static final int MIN_PASSWORD = 6;
    /** BCrypt 只取前 72 字节，超长口令必须拒绝，避免截断后与原口令不等价。 */
    private static final int MAX_PASSWORD = 72;

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;

    public AccountServiceImpl(SysUserMapper userMapper, SysRoleMapper roleMapper,
            SysUserRoleMapper userRoleMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public Long create(BaseCommands.NewAccount command) {
        String username = command.username() == null ? "" : command.username().trim();
        if (username.isEmpty() || username.length() > 64) {
            throw BizException.paramInvalid("用户名不能为空且长度不能超过 64");
        }
        validatePassword(command.rawPassword());
        if (command.role() == null) {
            throw BizException.paramInvalid("角色不能为空");
        }
        Long exists = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
        if (exists != null && exists > 0) {
            throw BizException.conflict("用户名已存在");
        }
        Long roleId = roleMapper.selectIdByCode(command.role().name());
        if (roleId == null) {
            throw BizException.unprocessable("角色字典缺少 " + command.role().name() + "，请先执行初始化脚本");
        }
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(command.rawPassword()));
        user.setEnabled(true);
        userMapper.insert(user);
        userRoleMapper.insert(new SysUserRole(user.getId(), roleId));
        return user.getId();
    }

    @Override
    @Transactional
    public void resetPassword(Long userId, String rawPassword) {
        validatePassword(rawPassword);
        requireUser(userId);
        SysUser patch = new SysUser();
        patch.setId(userId);
        patch.setPasswordHash(passwordEncoder.encode(rawPassword));
        userMapper.updateById(patch);
    }

    @Override
    @Transactional
    public void setEnabled(Long userId, boolean enabled) {
        requireUser(userId);
        SysUser patch = new SysUser();
        patch.setId(userId);
        patch.setEnabled(enabled);
        userMapper.updateById(patch);
    }

    private SysUser requireUser(Long userId) {
        SysUser user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) {
            throw BizException.notFound("账号不存在");
        }
        return user;
    }

    private void validatePassword(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < MIN_PASSWORD || rawPassword.length() > MAX_PASSWORD) {
            throw BizException.paramInvalid("密码长度必须在 " + MIN_PASSWORD + " 到 " + MAX_PASSWORD + " 之间");
        }
    }
}
