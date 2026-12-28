package com.neuedu.cloudhospital.modules.triage.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.modules.base.service.ScheduleQuotaService;
import com.neuedu.cloudhospital.modules.triage.mapper.RegistrationStore;
import com.neuedu.cloudhospital.shared.api.DoctorQueryApi;
import com.neuedu.cloudhospital.shared.api.PatientQueryApi;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.dto.DoctorDTO;
import com.neuedu.cloudhospital.shared.dto.PatientDTO;
import com.neuedu.cloudhospital.shared.dto.RegistrationDTO;
import com.neuedu.cloudhospital.shared.dto.TriageSummaryDTO;
import com.neuedu.cloudhospital.shared.enums.Gender;
import com.neuedu.cloudhospital.shared.enums.RegistrationStatus;
import com.neuedu.cloudhospital.shared.enums.Role;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** 挂号业务：直接/导诊路径、幂等重放，以及号源失败时不写入后续业务记录。 */
class RegistrationServiceTest {
    private static final long PATIENT_ID = 101L;
    private static final long SCHEDULE_ID = 401L;

    private RegistrationStore store;
    private ScheduleQuotaService quota;
    private PatientQueryApi patients;
    private DoctorQueryApi doctors;
    private InterviewService interviews;
    private RegistrationService service;

    @BeforeEach
    void setUp() {
        store = mock(RegistrationStore.class);
        quota = mock(ScheduleQuotaService.class);
        patients = mock(PatientQueryApi.class);
        doctors = mock(DoctorQueryApi.class);
        interviews = mock(InterviewService.class);
        service = new RegistrationService(store, quota, patients, doctors, interviews);
        authenticatePatient(PATIENT_ID);

        when(store.claim(eq(PATIENT_ID), anyString(), anyString())).thenAnswer(invocation ->
                new RegistrationStore.IdempotencyClaim(invocation.getArgument(2), null));
        when(patients.getPatient(PATIENT_ID)).thenReturn(patient(PATIENT_ID));
        when(store.registrationExists(PATIENT_ID, SCHEDULE_ID)).thenReturn(false);
        when(store.schedule(SCHEDULE_ID)).thenReturn(Optional.of(new RegistrationStore.ScheduleSnapshot(
                SCHEDULE_ID, 201L, 301L, LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1))));
        when(doctors.getDoctor(201L)).thenReturn(new DoctorDTO(201L, "医生甲", 301L, "主治医师", "全科"));
        when(store.nextQueueNumber(SCHEDULE_ID)).thenReturn(1);
        when(store.insertRegistration(null, PATIENT_ID, SCHEDULE_ID, "患者甲", "MR0001", 1))
                .thenReturn(501L);
        when(store.insertEncounter(501L, PATIENT_ID, 201L, 301L)).thenReturn(601L);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void directRegistrationCreatesEncounterAndReservesOneSlot() {
        RegistrationDTO result = service.create("401", null, true, "direct-key");

        assertThat(result).isEqualTo(new RegistrationDTO(501L, PATIENT_ID, SCHEDULE_ID, 601L,
                RegistrationStatus.BOOKED));
        verify(quota).reserve(SCHEDULE_ID);
        verify(store).insertRegistration(null, PATIENT_ID, SCHEDULE_ID, "患者甲", "MR0001", 1);
        verify(store).insertEncounter(501L, PATIENT_ID, 201L, 301L);
        verify(interviews, never()).verifyOwnership(anyLong(), anyLong());
        verify(interviews, never()).summary(anyLong());
    }

    @Test
    void triageRegistrationVerifiesOwnershipAndRequiresSummary() {
        when(interviews.summary(701L))
                .thenReturn(new TriageSummaryDTO(null, "咳嗽", List.of("咳嗽"), "两天", null));
        when(store.insertRegistration(701L, PATIENT_ID, SCHEDULE_ID, "患者甲", "MR0001", 1))
                .thenReturn(502L);
        when(store.insertEncounter(502L, PATIENT_ID, 201L, 301L)).thenReturn(602L);

        RegistrationDTO result = service.create("401", "701", true, "triage-key");

        assertThat(result.encounterId()).isEqualTo(602L);
        verify(interviews).verifyOwnership(701L, PATIENT_ID);
        verify(interviews).summary(701L);
        verify(store).insertRegistration(701L, PATIENT_ID, SCHEDULE_ID, "患者甲", "MR0001", 1);
        verify(quota).reserve(SCHEDULE_ID);
    }

    @Test
    void completedIdempotentReplayReturnsSameRegistrationAndLatestStatusBeforeReadingSession() {
        RegistrationDTO current = new RegistrationDTO(501L, PATIENT_ID, SCHEDULE_ID, 601L,
                RegistrationStatus.CHECKED_IN);
        when(store.claim(eq(PATIENT_ID), eq("replay-key"), anyString())).thenAnswer(invocation ->
                new RegistrationStore.IdempotencyClaim(invocation.getArgument(2), 501L));
        when(store.registration(501L)).thenReturn(Optional.of(current));

        RegistrationDTO replay = service.create("401", "701", true, "replay-key");

        assertThat(replay.registrationId()).isEqualTo(501L);
        assertThat(replay.encounterId()).isEqualTo(601L);
        assertThat(replay.status()).isEqualTo(RegistrationStatus.CHECKED_IN);
        verify(patients, never()).getPatient(anyLong());
        verify(interviews, never()).verifyOwnership(anyLong(), anyLong());
        verify(interviews, never()).summary(anyLong());
        verify(store, never()).schedule(anyLong());
        verify(quota, never()).reserve(anyLong());
        verify(store, never()).insertRegistration(
                anyLong(), anyLong(), anyLong(), anyString(), anyString(), org.mockito.ArgumentMatchers.anyInt());
        verify(store, never()).insertEncounter(anyLong(), anyLong(), anyLong(), anyLong());
    }

    @Test
    void sameKeyWithDifferentRequestContentConflictsBeforeAnyRegistrationWork() {
        when(store.claim(eq(PATIENT_ID), eq("replay-key"), anyString()))
                .thenReturn(new RegistrationStore.IdempotencyClaim("different-request-hash", 501L));

        assertThatThrownBy(() -> service.create("401", null, true, "replay-key"))
                .isInstanceOf(RegistrationService.Failure.class)
                .satisfies(error -> {
                    var failure = (RegistrationService.Failure) error;
                    assertThat(failure.status).isEqualTo(409);
                    assertThat(failure.code).isEqualTo(10009);
                });

        verify(store, never()).registration(anyLong());
        verify(patients, never()).getPatient(anyLong());
        verify(quota, never()).reserve(anyLong());
        verify(store, never()).insertEncounter(anyLong(), anyLong(), anyLong(), anyLong());
    }

    @Test
    void aFullScheduleStopsBeforeQueueAndRegistrationWrites() {
        org.mockito.Mockito.doThrow(com.neuedu.cloudhospital.common.exception.BizException
                .conflict("该排班号源已约满")).when(quota).reserve(SCHEDULE_ID);

        assertThatThrownBy(() -> service.create("401", null, true, "full-key"))
                .isInstanceOf(com.neuedu.cloudhospital.common.exception.BizException.class);

        verify(store, never()).nextQueueNumber(anyLong());
        verify(store, never()).insertRegistration(
                anyLong(), anyLong(), anyLong(), anyString(), anyString(), org.mockito.ArgumentMatchers.anyInt());
        verify(store, never()).insertEncounter(anyLong(), anyLong(), anyLong(), anyLong());
    }

    @Test
    void expiredScheduleIsRejectedByQuotaServiceWithoutCreatingRegistrationOrEncounter() {
        when(store.schedule(SCHEDULE_ID)).thenReturn(Optional.of(new RegistrationStore.ScheduleSnapshot(
                SCHEDULE_ID, 201L, 301L, LocalDate.now(ZoneId.of("Asia/Shanghai")).minusDays(1))));
        org.mockito.Mockito.doThrow(BizException.unprocessable("该排班时段已截止"))
                .when(quota).reserve(SCHEDULE_ID);

        assertThatThrownBy(() -> service.create("401", null, true, "expired-key"))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    var error = ((BizException) ex).errorCode();
                    assertThat(error).isEqualTo(ErrorCode.UNPROCESSABLE);
                    assertThat(error.status().value()).isEqualTo(422);
                    assertThat(error.code()).isEqualTo(10022);
                });

        verify(quota).reserve(SCHEDULE_ID);
        verify(store, never()).nextQueueNumber(anyLong());
        verify(store, never()).insertRegistration(
                anyLong(), anyLong(), anyLong(), anyString(), anyString(), org.mockito.ArgumentMatchers.anyInt());
        verify(store, never()).insertEncounter(anyLong(), anyLong(), anyLong(), anyLong());
    }

    @Test
    void invalidIdempotencyKeysAreRejectedBeforeClaimingOrReservingQuota() {
        List<String> invalidKeys = List.of(
                "has space", " leading", "trailing ", "dot.key", "中文键", "", "a".repeat(129));

        for (String key : invalidKeys) {
            assertThatThrownBy(() -> service.create("401", null, true, key))
                    .isInstanceOf(RegistrationService.Failure.class)
                    .satisfies(error -> {
                        var failure = (RegistrationService.Failure) error;
                        assertThat(failure.status).isEqualTo(400);
                        assertThat(failure.code).isEqualTo(10001);
                    });
        }

        verify(store, never()).claim(anyLong(), anyString(), anyString());
        verify(quota, never()).reserve(anyLong());
        verify(store, never()).insertEncounter(anyLong(), anyLong(), anyLong(), anyLong());
    }

    private static PatientDTO patient(long patientId) {
        return new PatientDTO(patientId, "MR0001", "患者甲", Gender.UNKNOWN, LocalDate.of(2000, 1, 1));
    }

    static void authenticatePatient(long patientId) {
        CurrentUserDTO principal = new CurrentUserDTO(9001L, Role.PATIENT, patientId, null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }
}
