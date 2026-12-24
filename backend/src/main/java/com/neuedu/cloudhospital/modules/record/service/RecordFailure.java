package com.neuedu.cloudhospital.modules.record.service;

/** 本模块的业务异常。status 是 HTTP 状态码，code 是给前端识别具体原因的业务码。 */
public class RecordFailure extends RuntimeException {
    public final int status;
    public final int code;

    public RecordFailure(int status, int code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    /** 请求内容不符合业务要求，例如主诉缺失。 */
    public static void require(boolean valid, String message) {
        if (!valid) throw new RecordFailure(422, 10022, message);
    }

    /** 权限不足时统一返回拒绝访问，避免暴露其他患者的资料。 */
    public static void allow(boolean authorized) {
        if (!authorized) throw new RecordFailure(403, 20003, "无权操作本次就诊");
    }

    /** 当前数据状态与操作冲突，例如两位操作者保存了同一个旧版本。 */
    public static void check(boolean valid, String message) {
        if (!valid) throw new RecordFailure(409, 10009, message);
    }

    public static RecordFailure missing() {
        return new RecordFailure(404, 10004, "未找到对应数据");
    }
}
