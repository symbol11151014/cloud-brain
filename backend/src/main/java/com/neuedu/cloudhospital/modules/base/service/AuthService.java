package com.neuedu.cloudhospital.modules.base.service;

import com.neuedu.cloudhospital.modules.base.dto.LoginRequest;
import com.neuedu.cloudhospital.modules.base.vo.LoginResult;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;

/** 登录与当前用户。角色与关联编号一律由服务端从数据库判定。 */
public interface AuthService {

    LoginResult login(LoginRequest request);

    /** 读取当前令牌对应的身份，用于 GET /auth/me。 */
    CurrentUserDTO currentUser();
}
