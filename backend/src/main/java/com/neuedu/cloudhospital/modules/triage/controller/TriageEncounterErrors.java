package com.neuedu.cloudhospital.modules.triage.controller;

import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.util.TraceIds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 挂号与就诊控制器的未知异常出口。
 *
 * <p>只覆盖这两个控制器，避免与导诊、处方和病历模块各自的异常处理争夺异常。
 * 控制器内更具体的业务异常处理器优先于这里的兜底方法。</p>
 */
@RestControllerAdvice(assignableTypes = {RegistrationController.class, EncounterController.class})
public class TriageEncounterErrors {
    private static final Logger log = LoggerFactory.getLogger(TriageEncounterErrors.class);

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> unsupportedMediaType(HttpMediaTypeNotSupportedException ex) {
        return clientError(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "不支持的请求格式");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> unsupportedMethod(HttpRequestMethodNotSupportedException ex) {
        return clientError(HttpStatus.METHOD_NOT_ALLOWED, "不支持的请求方法");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unexpected(Exception ex) {
        String traceId = TraceIds.current();
        log.error("挂号或就诊接口未预期异常 traceId={}", traceId, ex);
        ErrorCode code = ErrorCode.INTERNAL;
        return ResponseEntity.status(code.status())
                .body(new ApiResponse<>(code.code(), code.defaultMessage(), null, traceId));
    }

    private ResponseEntity<ApiResponse<Void>> clientError(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(new ApiResponse<>(ErrorCode.PARAM_INVALID.code(), message, null, TraceIds.current()));
    }
}
