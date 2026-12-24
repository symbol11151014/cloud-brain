package com.neuedu.cloudhospital.modules.base.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;

/**
 * 排班与号源，对应 base_schedule。医生+日期+时段唯一。
 * 剩余号源只能由号源服务按“remaining_quota > 0 / remaining_quota < quota”条件更新。
 */
@TableName("base_schedule")
public class BaseSchedule {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long doctorId;

    private Long departmentId;

    private LocalDate visitDate;

    /** 存 VisitSlot 枚举名。 */
    private String timeSlot;

    private Integer quota;

    private Integer remainingQuota;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(Long doctorId) {
        this.doctorId = doctorId;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public LocalDate getVisitDate() {
        return visitDate;
    }

    public void setVisitDate(LocalDate visitDate) {
        this.visitDate = visitDate;
    }

    public String getTimeSlot() {
        return timeSlot;
    }

    public void setTimeSlot(String timeSlot) {
        this.timeSlot = timeSlot;
    }

    public Integer getQuota() {
        return quota;
    }

    public void setQuota(Integer quota) {
        this.quota = quota;
    }

    public Integer getRemainingQuota() {
        return remainingQuota;
    }

    public void setRemainingQuota(Integer remainingQuota) {
        this.remainingQuota = remainingQuota;
    }
}
