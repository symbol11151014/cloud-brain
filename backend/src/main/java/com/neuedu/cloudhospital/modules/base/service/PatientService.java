package com.neuedu.cloudhospital.modules.base.service;

import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.dto.PatientDTO;

/**
 * 患者档案：对外只提供查询，写能力只走模块内 Service（组长口径：暂不新增公共写接口，
 * 等主流程跑通后再统一讨论是否补 {@code POST /patients}、{@code PUT /patients/{id}}）。
 *
 * <p>错误语义：患者不存在 404 / 10004；存在但无权查看 403 / 20003。两者不可混用，
 * 否则会把“记录不存在”与“越权”混成同一个结果。
 */
public interface PatientService {

    /** HTTP 层使用：本人或处于 IN_PROGRESS 接诊关系的医生，其余 403；无上下文 401。 */
    PatientDTO detail(Long patientId, CurrentUserDTO caller);

    /**
     * 模块内部（处方 / 病历 / AI 任务）使用，不得由 Controller 暴露。
     * 只放宽调用位置、不放宽身份：必须有认证上下文，且与 {@link #detail} 同规则；
     * 无上下文直接 401，不提供系统级旁路。
     */
    PatientDTO getForInternal(Long patientId);

    /** 建档：账号不存在 404、账号已绑定档案或病历号重复 409。 */
    PatientDTO create(BaseCommands.NewPatient command);

    /** 改档：姓名 / 性别 / 出生日期，不做部分字段的隐式补全，未传字段按 400 处理。 */
    PatientDTO update(Long patientId, BaseCommands.PatientUpdate command);
}
