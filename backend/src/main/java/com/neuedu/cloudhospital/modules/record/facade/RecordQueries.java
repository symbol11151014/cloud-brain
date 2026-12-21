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

@Component
@Profile({"mysql","prod","record-test"})
public class RecordQueries implements HealthProfileQueryApi, MedicalRecordQueryApi {
    private final RecordAccess access;
    private final RecordMapper mapper;

    public RecordQueries(RecordAccess access,RecordMapper mapper) {
        this.access=access;
        this.mapper=mapper;
    }

    public HealthProfileDTO getHealthProfile(Long patientId) {
        access.patient(patientId);
        return mapper.profile(patientId);
    }

    public List<MedicalRecordSummaryDTO> listArchived(Long patientId) {
        access.patient(patientId);
        return mapper.history(patientId);
    }

    public boolean isArchived(Long encounterId) {
        access.doctor(encounterId);
        return mapper.archived(encounterId);
    }
}
