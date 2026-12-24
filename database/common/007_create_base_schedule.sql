-- 007_create_base_schedule.sql
-- 维护方：第一组（公共基础服务）　对应契约：GET /schedules、DoctorQueryApi.listSchedules
-- 号源不变量：0 <= remaining_quota <= quota，只能由 ScheduleQuotaService 的条件更新改变。
SET NAMES utf8mb4;

CREATE TABLE base_schedule (
    id              BIGINT      NOT NULL AUTO_INCREMENT COMMENT '排班编号，对应 API 的 scheduleId',
    doctor_id       BIGINT      NOT NULL COMMENT '医生编号，base_doctor.id',
    department_id   BIGINT      NOT NULL COMMENT '科室编号，base_department.id',
    visit_date      DATE        NOT NULL COMMENT '出诊日期',
    time_slot       VARCHAR(32) NOT NULL COMMENT '时段，取值 MORNING / AFTERNOON / EVENING',
    quota           INT         NOT NULL COMMENT '总号源',
    remaining_quota INT         NOT NULL COMMENT '剩余号源',
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_base_schedule_slot (doctor_id, visit_date, time_slot),
    KEY idx_base_schedule_dept_date (department_id, visit_date),
    CONSTRAINT fk_base_schedule_doctor FOREIGN KEY (doctor_id) REFERENCES base_doctor (id),
    CONSTRAINT fk_base_schedule_department FOREIGN KEY (department_id) REFERENCES base_department (id),
    CONSTRAINT ck_base_schedule_quota CHECK (remaining_quota >= 0 AND remaining_quota <= quota)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '排班与号源';
