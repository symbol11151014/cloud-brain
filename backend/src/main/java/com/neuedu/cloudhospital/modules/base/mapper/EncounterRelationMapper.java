package com.neuedu.cloudhospital.modules.base.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 只读 base_encounter 判断医生与患者“本次就诊”是否真正进入接诊。
 *
 * <p><b>只认 {@code IN_PROGRESS}</b>（接诊中）。两类状态被刻意排除：
 * <ul>
 *   <li>{@code WAITING}（已挂号候诊）：候诊阶段医生只需要姓名、病历号、号序这类必要信息，
 *       由挂号 / 就诊模块的候诊队列按最小字段集返回，不经本站的患者档案接口；</li>
 *   <li>{@code COMPLETED}（已完结）：仅凭历史上看过这个患者，不能持续获得其完整档案的访问权。</li>
 * </ul>
 *
 * <p>base_encounter 由挂号 / 就诊负责人创建与维护，本模块只读、绝不写。
 */
@Mapper
public interface EncounterRelationMapper {

    /**
     * 状态白名单只有 IN_PROGRESS；新增状态时必须同步评估是否应被授予档案访问权。
     */
    @Select("SELECT COUNT(*) FROM base_encounter "
            + "WHERE doctor_id = #{doctorId} AND patient_id = #{patientId} "
            + "AND status = 'IN_PROGRESS'")
    int countInProgressRelation(@Param("doctorId") Long doctorId, @Param("patientId") Long patientId);
}
