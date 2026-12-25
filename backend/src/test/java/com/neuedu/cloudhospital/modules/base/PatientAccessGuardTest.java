package com.neuedu.cloudhospital.modules.base;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.neuedu.cloudhospital.modules.base.mapper.EncounterRelationMapper;
import com.neuedu.cloudhospital.modules.base.service.impl.PatientAccessGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

/**
 * 接诊关系判定必须是 fail-closed，且只有 IN_PROGRESS（接诊中）才放行。
 * 这组用例守住的是越权风险，改动 guard 时先跑它们。
 */
class PatientAccessGuardTest {

    private EncounterRelationMapper relationMapper;
    private PatientAccessGuard guard;

    @BeforeEach
    void setUp() {
        relationMapper = mock(EncounterRelationMapper.class);
        guard = new PatientAccessGuard(relationMapper);
    }

    @Test
    void inProgressEncounterAllowsDoctorToRead() {
        when(relationMapper.countInProgressRelation(201L, 101L)).thenReturn(1);

        assertThat(guard.doctorHasRelation(201L, 101L)).isTrue();
    }

    @Test
    void waitingEncounterOnlyIsDenied() {
        // 候诊阶段（WAITING）不在状态白名单内，SQL 命中 0 行：候诊信息走挂号模块的队列接口
        when(relationMapper.countInProgressRelation(201L, 101L)).thenReturn(0);

        assertThat(guard.doctorHasRelation(201L, 101L)).isFalse();
    }

    @Test
    void completedEncounterOnlyIsDenied() {
        // 只有历史已完结的就诊，SQL 里的状态白名单不会命中，count 为 0
        when(relationMapper.countInProgressRelation(202L, 101L)).thenReturn(0);

        assertThat(guard.doctorHasRelation(202L, 101L)).isFalse();
    }

    @Test
    void missingEncounterTableDeniesInsteadOfAllowing() {
        when(relationMapper.countInProgressRelation(201L, 101L)).thenThrow(
                new DataAccessResourceFailureException("Table 'cloud_hospital.base_encounter' doesn't exist"));

        assertThat(guard.doctorHasRelation(201L, 101L)).isFalse();
    }

    @Test
    void schemaMismatchAlsoDeniesAndDoesNotBecomeBackdoor() {
        when(relationMapper.countInProgressRelation(201L, 101L)).thenThrow(
                new DataAccessResourceFailureException("Unknown column 'doctor_id' in 'where clause'"));

        assertThat(guard.doctorHasRelation(201L, 101L)).isFalse();
    }

    @Test
    void anonymousOrHalfIdentityIsDenied() {
        assertThat(guard.doctorHasRelation(null, 101L)).isFalse();
        assertThat(guard.doctorHasRelation(201L, null)).isFalse();
    }
}
