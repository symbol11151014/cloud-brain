package com.neuedu.cloudhospital.modules.record.service;

public class RecordFailure extends RuntimeException {
    public final int status;
    public final int code;

    public RecordFailure(int status, int code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static void require(boolean valid, String message) {
        if (!valid) throw new RecordFailure(422, 10022, message);
    }

    public static void allow(boolean authorized) {
        if (!authorized) throw new RecordFailure(403, 20003, "无权操作本次就诊");
    }

    public static void check(boolean valid, String message) {
        if (!valid) throw new RecordFailure(409, 10009, message);
    }

    public static RecordFailure missing() {
        return new RecordFailure(404, 10004, "未找到对应数据");
    }
}
