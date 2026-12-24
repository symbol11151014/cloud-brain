package com.neuedu.cloudhospital.common.exception;

/** 可展示的业务异常，始终由 GlobalExceptionHandler 转成 ApiResponse。 */
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;

    public BizException(ErrorCode errorCode) {
        super(errorCode.defaultMessage());
        this.errorCode = errorCode;
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public static BizException paramInvalid(String message) {
        return new BizException(ErrorCode.PARAM_INVALID, message);
    }

    public static BizException notFound(String message) {
        return new BizException(ErrorCode.NOT_FOUND, message);
    }

    public static BizException forbidden(String message) {
        return new BizException(ErrorCode.FORBIDDEN, message);
    }

    public static BizException conflict(String message) {
        return new BizException(ErrorCode.CONFLICT, message);
    }

    public static BizException unprocessable(String message) {
        return new BizException(ErrorCode.UNPROCESSABLE, message);
    }

    public static BizException unauthorized() {
        return new BizException(ErrorCode.UNAUTHORIZED);
    }
}
