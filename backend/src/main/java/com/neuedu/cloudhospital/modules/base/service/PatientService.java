package com.neuedu.cloudhospital.modules.base.service;

import com.neuedu.cloudhospital.modules.base.dto.BaseCommands;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.dto.PatientDTO;

/** 患者档案：只读对外，写能力走模块内 Service。 */
public interface PatientService {

    /** HTTP 层使用：本人或存在接诊关系的医生，其余 403。 */
    PatientDTO detail(Long patientId, CurrentUserDTO caller);

    /** 内部调用使用：受信上下文存在时按同一规则判定，无上下文视为系统调用。 */
    PatientDTO getForInternal(Long patientId);

    PatientDTO create(BaseCommands.NewPatient command);

    PatientDTO update(Long patientId, BaseCommands.PatientUpdate command);
}
