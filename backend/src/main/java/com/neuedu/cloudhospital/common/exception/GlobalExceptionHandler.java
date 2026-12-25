package com.neuedu.cloudhospital.common.exception;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.common.util.TraceIds;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 公共基础服务（modules/base）的异常出口：任何异常都转成 ApiResponse，data 固定为 null，
 * 绝不把堆栈返回给调用方。错误码与 HTTP 状态码的对应关系见 ErrorCode。
 *
 * <p>作用域刻意限定在 {@code modules.base}：本组病历、处方模块各自有
 * {@code @RestControllerAdvice(assignableTypes=…)} 的错误出口，若此处再全局注册一个
 * 兜底 {@code Exception} 处理器，两个 advice 会争夺同一异常，可能把对方约定好的
 * 409 / 503 语义改成 500。跨模块统一的 404 由 {@link NotFoundAdvice} 单独负责。
 */
@RestControllerAdvice(basePackages = "com.neuedu.cloudhospital.modules.base")
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResponse<Void>> handleBiz(BizException ex) {
        ErrorCode code = ex.errorCode();
        log.info("业务异常 code={} message={} traceId={}", code.code(), ex.getMessage(), TraceIds.current());
        return ResponseEntity.status(code.status()).body(ApiResponses.fail(code.code(), ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleBodyInvalid(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage() == null ? error.getField() : error.getDefaultMessage())
                .findFirst()
                .orElse(ErrorCode.PARAM_INVALID.defaultMessage());
        return badRequest(message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraint(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .map(violation -> violation.getMessage())
                .findFirst()
                .orElse(ErrorCode.PARAM_INVALID.defaultMessage());
        return badRequest(message);
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<Void>> handleQueryInvalid(Exception ex) {
        String message = ErrorCode.PARAM_INVALID.defaultMessage();
        if (ex instanceof MissingServletRequestParameterException missing) {
            message = "缺少必填参数 " + missing.getParameterName();
        } else if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            message = "参数 " + mismatch.getName() + " 格式不正确";
        }
        return badRequest(message);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, HandlerMethodValidationException.class})
    public ResponseEntity<ApiResponse<Void>> handleUnreadable(Exception ex) {
        return badRequest(ErrorCode.PARAM_INVALID.defaultMessage());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex) {
        // 契约未定义 405，按参数错误归类，保持 data:null
        return badRequest("不支持的请求方法 " + ex.getMethod());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        log.error("未预期异常 traceId={}", TraceIds.current(), ex);
        ErrorCode code = ErrorCode.INTERNAL;
        return ResponseEntity.status(code.status()).body(ApiResponses.fail(code.code(), code.defaultMessage()));
    }

    private ResponseEntity<ApiResponse<Void>> badRequest(String message) {
        ErrorCode code = ErrorCode.PARAM_INVALID;
        return ResponseEntity.status(code.status()).body(ApiResponses.fail(code.code(), message));
    }

    /** 供测试断言使用的最简错误码清单。 */
    public static List<Integer> supportedCodes() {
        return List.of(ErrorCode.INTERNAL.code(), ErrorCode.PARAM_INVALID.code(),
                ErrorCode.UNAUTHORIZED.code(), ErrorCode.LOGIN_FAILED.code());
    }
}
