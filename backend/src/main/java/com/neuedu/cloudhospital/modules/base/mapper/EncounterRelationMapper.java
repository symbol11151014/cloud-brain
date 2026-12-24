package com.neuedu.cloudhospital.modules.base.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 只读 base_encounter 判断医生与患者“本次就诊”是否关联。
 *
 * <p>只认进行中的关联：{@code WAITING}（已挂号候诊）与 {@code IN_PROGRESS}（接诊中）。
 * 已完结（{@code COMPLETED}）的历史就诊不计入——仅凭历史上看过这个患者，
 * 不能持续获得其完整档案的访问权。
 *
 * <p>base_encounter 由挂号 / 就诊负责人创建与维护，本模块只读、绝不写。
 */
@Mapper
public interface EncounterRelationMapper {

    /** 状态白名单与本类注释一致；新增状态时必须同步评估是否应被授予档案访问权。 */
    @Select("SELECT COUNT(*) FROM base_encounter "
            + "WHERE doctor_id = #{doctorId} AND patient_id = #{patientId} "
            + "AND status IN ('WAITING', 'IN_PROGRESS')")
    int countActiveRelation(@Param("doctorId") Long doctorId, @Param("patientId") Long patientId);
}
