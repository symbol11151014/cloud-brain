package com.neuedu.cloudhospital.modules.base;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.modules.base.converter.BaseConverter;
import com.neuedu.cloudhospital.modules.base.entity.BasePatient;
import com.neuedu.cloudhospital.modules.base.mapper.BasePatientMapper;
import com.neuedu.cloudhospital.modules.base.mapper.SysUserMapper;
import com.neuedu.cloudhospital.modules.base.service.impl.PatientAccessGuard;
import com.neuedu.cloudhospital.modules.base.service.impl.PatientServiceImpl;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.enums.Gender;
import com.neuedu.cloudhospital.shared.enums.Role;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 患者档案的读取授权：本人、接诊医生放行，其余 403，不存在 404。 */
class PatientServiceImplTest {

    private BasePatientMapper patientMapper;
    private PatientAccessGuard accessGuard;
    private PatientServiceImpl service;

    private final BasePatient patient101 = patient(101L, 1201L, "MR0001", "演示患者", "MALE");

    @BeforeEach
    void setUp() {
        patientMapper = mock(BasePatientMapper.class);
        accessGuard = mock(PatientAccessGuard.class);
        service = new PatientServiceImpl(patientMapper, mock(SysUserMapper.class), accessGuard);
        when(patientMapper.selectById(101L)).thenReturn(patient101);
    }

    @Test
    void patientCanReadOwnProfile() {
        var dto = service.detail(101L, principal(Role.PATIENT, 101L, null));

        assertThat(dto.patientId()).isEqualTo(101L);
        assertThat(dto.medicalRecordNo()).isEqualTo("MR0001");
        assertThat(dto.gender()).isEqualTo(Gender.MALE);
        assertThat(dto.birthDate()).isEqualTo(LocalDate.of(1998, 3, 12));
    }

    @Test
    void patientCannotReadSomeoneElseProfile() {
        assertThatThrownBy(() -> service.detail(101L, principal(Role.PATIENT, 102L, null)))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void doctorWithEncounterRelationCanRead() {
        when(accessGuard.doctorHasRelation(201L, 101L)).thenReturn(true);

        assertThat(service.detail(101L, principal(Role.DOCTOR, null, 201L)).name()).isEqualTo("演示患者");
    }

    @Test
    void doctorWithoutEncounterRelationIsForbidden() {
        when(accessGuard.doctorHasRelation(202L, 101L)).thenReturn(false);

        assertThatThrownBy(() -> service.detail(101L, principal(Role.DOCTOR, null, 202L)))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
    }

    @Test
    void unknownPatientIsNotFound() {
        when(patientMapper.selectById(999L)).thenReturn(null);

        assertThatThrownBy(() -> service.detail(999L, principal(Role.PATIENT, 101L, null)))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void unknownGenderFallsBackToUnknownInsteadOfFailingPage() {
        BasePatient broken = patient(104L, 1204L, "MR0004", "脏数据患者", "M");

        assertThat(BaseConverter.toPatient(broken).gender()).isEqualTo(Gender.UNKNOWN);
    }

    @Test
    void createRejectsDuplicateMedicalRecordNo() {
        when(patientMapper.selectById(any())).thenReturn(null);
        var userMapper = mock(SysUserMapper.class);
        when(userMapper.selectById(1301L)).thenReturn(new com.neuedu.cloudhospital.modules.base.entity.SysUser());
        when(patientMapper.countByMedicalRecordNo("MR0001")).thenReturn(1);
        PatientServiceImpl createService = new PatientServiceImpl(patientMapper, userMapper, accessGuard);

        assertThatThrownBy(() -> createService.create(new com.neuedu.cloudhospital.modules.base.dto.BaseCommands.NewPatient(
                1301L, "MR0001", "新患者", Gender.FEMALE, LocalDate.of(2000, 1, 1))))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).errorCode())
                .isEqualTo(ErrorCode.CONFLICT);
    }

    private CurrentUserDTO principal(Role role, Long patientId, Long doctorId) {
        return new CurrentUserDTO(1201L, role, patientId, doctorId);
    }

    private BasePatient patient(Long id, Long userId, String mrNo, String name, String gender) {
        BasePatient entity = new BasePatient();
        entity.setId(id);
        entity.setUserId(userId);
        entity.setMedicalRecordNo(mrNo);
        entity.setName(name);
        entity.setGender(gender);
        entity.setBirthDate(LocalDate.of(1998, 3, 12));
        return entity;
    }
}
