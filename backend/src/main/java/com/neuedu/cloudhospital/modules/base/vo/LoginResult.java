package com.neuedu.cloudhospital.modules.base.vo;

import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;

/** 登录结果，字段与契约 LoginResult 一致。 */
public record LoginResult(String accessToken, int expiresIn, CurrentUserDTO user) {
}
