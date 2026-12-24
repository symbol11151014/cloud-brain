package com.neuedu.cloudhospital.security;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.enums.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 受信身份的读取入口。
 *
 * <p>认证后的 principal 统一为契约里的 {@link CurrentUserDTO}，各模块直接
 * {@code (CurrentUserDTO) authentication.getPrincipal()} 或调用本类取值即可，无需再转换。
 * 身份只由 {@link JwtAuthenticationFilter} 依据验签通过的令牌写入，
 * 业务代码不得从请求参数、请求头或前端传入的角色自行拼接身份。
 */
public final class CurrentUsers {

    private CurrentUsers() {
    }

    /** 取当前登录身份；无受信上下文时抛 401 / 20001。 */
    public static CurrentUserDTO current() {
        CurrentUserDTO user = currentOrNull();
        if (user == null) {
            throw BizException.unauthorized();
        }
        return user;
    }

    /** 供内部调用判断是否存在受信上下文；系统任务（初始化、定时器）返回 null。 */
    public static CurrentUserDTO currentOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUserDTO user) {
            return user;
        }
        return null;
    }

    public static boolean isPatient(CurrentUserDTO user) {
        return user.role() == Role.PATIENT;
    }

    public static boolean isDoctor(CurrentUserDTO user) {
        return user.role() == Role.DOCTOR;
    }

    /** Spring Security 授权串，形如 ROLE_PATIENT。 */
    public static String authority(Role role) {
        return "ROLE_" + role.name();
    }
}
