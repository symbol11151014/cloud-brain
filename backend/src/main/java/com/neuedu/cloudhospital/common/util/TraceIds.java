package com.neuedu.cloudhospital.common.util;

import java.util.UUID;
import org.slf4j.MDC;

/** traceId 的读写入口，日志与响应共用同一个值。 */
public final class TraceIds {

    public static final String MDC_KEY = "traceId";
    public static final String HEADER = "X-Trace-Id";

    private TraceIds() {
    }

    public static String current() {
        String traceId = MDC.get(MDC_KEY);
        return traceId == null || traceId.isBlank() ? generate() : traceId;
    }

    public static String generate() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
