package com.neuedu.cloudhospital.modules.triage.controller;

import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import com.neuedu.cloudhospital.common.util.TraceIds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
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

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unexpected(Exception ex) {
        log.error("挂号或就诊接口未预期异常 traceId={}", TraceIds.current(), ex);
        ErrorCode code = ErrorCode.INTERNAL;
        return ResponseEntity.status(code.status())
                .body(ApiResponses.fail(code.code(), code.defaultMessage()));
    }
}
