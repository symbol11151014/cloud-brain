package com.neuedu.cloudhospital.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 公共错误码，取值与 docs/apifox/cloud-hospital.openapi.json 的 components.responses 一致。
 * 新增错误码前必须先更新契约，禁止只改本枚举。
 */
public enum ErrorCode {

    /** 兜底：契约未列出的服务端异常，仅用于防御，不对外承诺具体语义。 */
    INTERNAL(10000, HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误"),
    PARAM_INVALID(10001, HttpStatus.BAD_REQUEST, "请求参数错误"),
    NOT_FOUND(10004, HttpStatus.NOT_FOUND, "资源不存在"),
    CONFLICT(10009, HttpStatus.CONFLICT, "状态、版本、号源或幂等冲突"),
    UNPROCESSABLE(10022, HttpStatus.UNPROCESSABLE_ENTITY, "资料不完整或业务校验未通过"),
    UNAUTHORIZED(20001, HttpStatus.UNAUTHORIZED, "未登录或令牌已过期"),
    LOGIN_FAILED(20002, HttpStatus.UNAUTHORIZED, "账号或密码错误"),
    FORBIDDEN(20003, HttpStatus.FORBIDDEN, "无权访问该资源");

    private final int code;
    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(int code, HttpStatus status, String defaultMessage) {
        this.code = code;
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public int code() {
        return code;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
