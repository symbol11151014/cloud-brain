package com.neuedu.cloudhospital.modules.base.dto;

import com.neuedu.cloudhospital.shared.enums.Gender;
import com.neuedu.cloudhospital.shared.enums.Role;
import com.neuedu.cloudhospital.shared.enums.VisitSlot;
import java.time.LocalDate;

/**
 * 模块内写操作的入参。冻结契约只有查询接口，账号、档案、科室、医生、排班的写能力
 * 先以 Service 参数对象提供，供其他模块与数据初始化调用，不新开 HTTP 接口。
 */
public final class BaseCommands {

    private BaseCommands() {
    }

    /** 新建登录账号并绑定角色。密码为明文，落库前统一 BCrypt。 */
    public record NewAccount(String username, String rawPassword, Role role) {
    }

    /** 新建患者档案，账号需先由 NewAccount 创建。 */
    public record NewPatient(Long userId, String medicalRecordNo, String name, Gender gender, LocalDate birthDate) {
    }

    /** 修改患者基础资料，只允许改姓名、性别、出生日期。 */
    public record PatientUpdate(String name, Gender gender, LocalDate birthDate) {
    }

    public record NewDepartment(String code, String name, String description) {
    }

    public record DepartmentUpdate(String name, String description) {
    }

    public record NewDoctor(Long userId, Long departmentId, String name, String title, String specialty) {
    }

    public record DoctorUpdate(Long departmentId, String name, String title, String specialty) {
    }

    /** 新增排班即发布号源，初始剩余号源等于总号源。 */
    public record NewSchedule(Long doctorId, Long departmentId, LocalDate visitDate, VisitSlot timeSlot, int quota) {
    }
}
