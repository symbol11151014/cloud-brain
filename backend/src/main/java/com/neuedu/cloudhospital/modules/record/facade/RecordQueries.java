package com.neuedu.cloudhospital.modules.record.facade;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import java.util.*;
import static com.neuedu.cloudhospital.modules.record.service.RecordFailure.*;
import com.neuedu.cloudhospital.shared.api.*;
import com.neuedu.cloudhospital.modules.record.mapper.RecordMapper;
import com.neuedu.cloudhospital.modules.record.service.RecordAccess;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;

/** 给其他组调用的 Java 查询入口。调用方沿用当前登录身份，无需通过 HTTP 再请求一次。 */
@Component
@Profile({"mysql","prod","record-test"})
public class RecordQueries implements HealthProfileQueryApi, MedicalRecordQueryApi {
    private final RecordAccess access;
    private final RecordMapper mapper;

    public RecordQueries(RecordAccess access,RecordMapper mapper) {
        this.access=access;
        this.mapper=mapper;
    }

    /** 处方组用这里的过敏史和当前用药做复核。查询前检查患者访问权限。 */
    public HealthProfileDTO getHealthProfile(Long patientId) {
        access.patient(patientId);
        return mapper.profile(patientId);
    }

    /** 只提供已归档的摘要，未审核草稿不进入既往病历清单。 */
    public List<MedicalRecordSummaryDTO> listArchived(Long patientId) {
        access.patient(patientId);
        return mapper.history(patientId);
    }

    /** 供处方写入及完成就诊前检查。先核实接诊关系，避免将越权误判为尚未归档。 */
    public boolean isArchived(Long encounterId) {
        access.doctor(encounterId);
        return mapper.archived(encounterId);
    }
}
