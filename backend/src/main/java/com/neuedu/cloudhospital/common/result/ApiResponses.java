package com.neuedu.cloudhospital.common.result;

import com.neuedu.cloudhospital.common.util.TraceIds;
import java.util.List;

/** 统一响应装配，保证 code/message/traceId 与契约一致。 */
public final class ApiResponses {

    public static final int SUCCESS_CODE = 0;
    public static final String SUCCESS_MESSAGE = "操作成功";

    private ApiResponses() {
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(SUCCESS_CODE, SUCCESS_MESSAGE, data, TraceIds.current());
    }

    public static <T> ApiResponse<T> fail(int code, String message) {
        return new ApiResponse<>(code, message, null, TraceIds.current());
    }

    public static <T> PageResult<T> page(List<T> records, long total, int pageNum, int pageSize) {
        int safeTotal = total > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) total;
        return new PageResult<>(records, safeTotal, pageNum, pageSize);
    }
}
