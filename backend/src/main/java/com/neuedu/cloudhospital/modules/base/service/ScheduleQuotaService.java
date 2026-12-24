package com.neuedu.cloudhospital.modules.base.service;

/**
 * 排班号源写入能力。实现方须以 REQUIRED 传播加入调用方当前事务，且不得吞掉业务异常。
 */
public interface ScheduleQuotaService {
    class Failure extends RuntimeException {
        public final int status;
        public final int code;

        public Failure(int status, int code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }
    }

    /** 原子预留指定数量的号源；不足时抛出 409 / 10009 业务冲突。 */
    void reserve(Long scheduleId, int count);

    /** 补偿此前已提交事务中的号源预留；挂号事务回滚时不得再调用此方法。 */
    void release(Long scheduleId, int count);
}
