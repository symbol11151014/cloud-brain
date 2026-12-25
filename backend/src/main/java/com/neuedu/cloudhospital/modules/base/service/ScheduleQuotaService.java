package com.neuedu.cloudhospital.modules.base.service;

/**
 * 号源扣减与释放。挂号事务直接注入本接口，避免模块间再走一次 HTTP。
 * 所有方法都必须运行在调用方事务内（PROPAGATION_REQUIRED），与方法内的挂号、就诊写入同事务提交或回滚。
 */
public interface ScheduleQuotaService {

    /**
     * 条件扣减一个号，返回扣减后的剩余号源；号源已满抛 409 / 10009。
     * 时段已过挂号截止时间抛 422 / 10022（口径见 ScheduleTimeRule），避免预约过期排班。
     */
    int reserve(Long scheduleId);

    /** 释放一个号，返回释放后的剩余号源；已无占用可释放抛 409 / 10009。 */
    int release(Long scheduleId);

    /** 读取当前剩余号源，排班不存在抛 404 / 10004。 */
    int remaining(Long scheduleId);
}
