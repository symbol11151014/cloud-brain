package com.neuedu.cloudhospital.common.util;

import com.neuedu.cloudhospital.common.exception.BizException;

/**
 * 路径与查询参数中的编号解析。契约要求十进制正整数字符串且不超过 Long.MAX_VALUE，
 * 非法取值一律 400 / 10001，不做静默截断。
 */
public final class Ids {

    private static final String PATTERN = "^[1-9][0-9]{0,18}$";

    private Ids() {
    }

    public static Long parse(String raw, String paramName) {
        if (raw == null || !raw.matches(PATTERN)) {
            throw BizException.paramInvalid(paramName + " 必须是十进制正整数字符串");
        }
        try {
            return Long.valueOf(raw);
        } catch (NumberFormatException ex) {
            throw BizException.paramInvalid(paramName + " 超出可表示范围");
        }
    }

    public static Long parseOptional(String raw, String paramName) {
        return raw == null || raw.isBlank() ? null : parse(raw, paramName);
    }
}
