package com.neuedu.cloudhospital.common.exception;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.result.ApiResponses;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全站 404 出口：路径不存在时也返回契约里的 ApiResponse，而不是 Spring 默认错误体。
 *
 * <p>刻意只处理 {@link NoResourceFoundException}——它发生在路由层，不会与各模块自己的
 * 业务异常出口重叠，所以可以安全地全局注册。业务异常的兜底仍留在
 * {@link GlobalExceptionHandler} 内，且只在 modules.base 生效。
 */
@RestControllerAdvice
public class NotFoundAdvice {

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoHandler(NoResourceFoundException ex) {
        ErrorCode code = ErrorCode.NOT_FOUND;
        return ResponseEntity.status(code.status()).body(ApiResponses.fail(code.code(), "接口不存在"));
    }
}
