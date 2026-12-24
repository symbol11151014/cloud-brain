package com.neuedu.cloudhospital.modules.base.service;

import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;

/** 账号管理：新建账号、重置密码、启用停用。写能力不对外开放 HTTP 接口。 */
public interface AccountService {

    Long create(BaseCommands.NewAccount command);

    void resetPassword(Long userId, String rawPassword);

    void setEnabled(Long userId, boolean enabled);
}
