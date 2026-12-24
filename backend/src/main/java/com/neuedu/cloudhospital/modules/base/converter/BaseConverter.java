package com.neuedu.cloudhospital.modules.base.converter;

import com.neuedu.cloudhospital.modules.base.entity.BaseDepartment;
import com.neuedu.cloudhospital.modules.base.entity.BaseDoctor;
import com.neuedu.cloudhospital.modules.base.entity.BasePatient;
import com.neuedu.cloudhospital.modules.base.entity.BaseSchedule;
import com.neuedu.cloudhospital.shared.dto.DepartmentDTO;
import com.neuedu.cloudhospital.shared.dto.DoctorDTO;
import com.neuedu.cloudhospital.shared.dto.PatientDTO;
import com.neuedu.cloudhospital.shared.dto.ScheduleDTO;
import com.neuedu.cloudhospital.shared.enums.Gender;
import com.neuedu.cloudhospital.shared.enums.VisitSlot;

/** 实体到共享 DTO 的唯一转换点，禁止在 controller 里拼装。 */
public final class BaseConverter {

    private BaseConverter() {
    }

    public static PatientDTO toPatient(BasePatient entity) {
        return new PatientDTO(entity.getId(), entity.getMedicalRecordNo(), entity.getName(),
                gender(entity.getGender()), entity.getBirthDate());
    }

    public static DepartmentDTO toDepartment(BaseDepartment entity) {
        return new DepartmentDTO(entity.getId(), entity.getCode(), entity.getName(), entity.getDescription());
    }

    public static DoctorDTO toDoctor(BaseDoctor entity) {
        return new DoctorDTO(entity.getId(), entity.getName(), entity.getDepartmentId(), entity.getTitle(),
                entity.getSpecialty());
    }

    public static ScheduleDTO toSchedule(BaseSchedule entity) {
        return new ScheduleDTO(entity.getId(), entity.getDoctorId(), entity.getDepartmentId(),
                entity.getVisitDate(), visitSlot(entity.getTimeSlot()), entity.getRemainingQuota());
    }

    /** 脏数据不应导致整页 500，未知性别按 UNKNOWN 展示，由数据初始化脚本保证取值正确。 */
    public static Gender gender(String raw) {
        if (raw == null) {
            return Gender.UNKNOWN;
        }
        try {
            return Gender.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return Gender.UNKNOWN;
        }
    }

    /** 时段是排班的关键业务列，取值非法必须暴露为数据问题，不做兜底。 */
    public static VisitSlot visitSlot(String raw) {
        if (raw == null) {
            throw new IllegalStateException("base_schedule.time_slot 为空，请检查初始化脚本");
        }
        try {
            return VisitSlot.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("base_schedule.time_slot 取值非法：" + raw);
        }
    }
}
