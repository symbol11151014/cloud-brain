package com.neuedu.cloudhospital.common.result;

import com.fasterxml.jackson.annotation.JsonInclude;

public record ApiResponse<T>(int code, String message,
        @JsonInclude(JsonInclude.Include.ALWAYS) T data, String traceId) {}
