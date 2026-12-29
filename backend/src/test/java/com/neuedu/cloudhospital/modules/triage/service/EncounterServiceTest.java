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

import com.neuedu.cloudhospital.modules.triage.mapper.RegistrationStore;
import com.neuedu.cloudhospital.shared.api.MedicalRecordQueryApi;
import com.neuedu.cloudhospital.shared.api.PrescriptionQueryApi;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.enums.EncounterStatus;
import com.neuedu.cloudhospital.shared.enums.RegistrationStatus;
import com.neuedu.cloudhospital.shared.enums.Role;
import com.neuedu.cloudhospital.shared.enums.VisitSlot;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** 接诊权限与幂等行为：只允许所属医生接诊，同键重放稳定，换键重试由前端按状态绕过。 */
class EncounterServiceTest {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final LocalDate VISIT_DATE = LocalDate.of(2027, 1, 5);

    private RegistrationStore store;
    private EncounterService service;

    @BeforeEach
    void setUp() {
        store = mock(RegistrationStore.class);
        service = serviceOn(VISIT_DATE);
        authenticateDoctor(201L);
    }

    private EncounterService serviceOn(LocalDate date) {
        Clock clock = Clock.fixed(date.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);
        return new EncounterService(store,
                mock(ObjectProvider.class), mock(ObjectProvider.class), clock);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void doctorCannotStartEncounterOwnedByAnotherDoctor() {
        authenticateDoctor(202L);
        when(store.encounter(601L, true)).thenReturn(Optional.of(encounter(201L,
                EncounterStatus.WAITING, RegistrationStatus.BOOKED)));

        assertThatThrownBy(() -> service.start(601L, "start-key"))
                .isInstanceOf(EncounterService.Failure.class)
                .satisfies(error -> {
                    var failure = (EncounterService.Failure) error;
                    assertThat(failure.status).isEqualTo(403);
                    assertThat(failure.code).isEqualTo(20003);
                });

        verify(store, never()).claimEncounterAction(eq(601L), anyString(), anyString(), anyString());
        verify(store, never()).updateStarted(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void sameIdempotencyKeyReplayReturnsExistingInProgressEncounter() {
        service = serviceOn(VISIT_DATE.plusDays(1));
        when(store.encounter(601L, true)).thenReturn(Optional.of(encounter(201L,
                EncounterStatus.IN_PROGRESS, RegistrationStatus.CHECKED_IN)));
        when(store.claimEncounterAction(eq(601L), eq("startEncounter"), eq("start-key"), anyString()))
                .thenAnswer(invocation -> new RegistrationStore.EncounterActionClaim(
                        invocation.getArgument(2), invocation.getArgument(3), true));

        var result = service.start(601L, "start-key");

        assertThat(result.status()).isEqualTo(EncounterStatus.IN_PROGRESS);
        verify(store, never()).updateStarted(org.mockito.ArgumentMatchers.any());
        verify(store, never()).completeEncounterAction(601L, "startEncounter");
    }

    @Test
    void differentKeyCannotRepeatStartAndFrontendShouldOpenExistingEncounterDirectly() {
        when(store.encounter(601L, true)).thenReturn(Optional.of(encounter(201L,
                EncounterStatus.WAITING, RegistrationStatus.BOOKED)));
        when(store.claimEncounterAction(eq(601L), eq("startEncounter"), eq("new-key"), anyString()))
                .thenReturn(new RegistrationStore.EncounterActionClaim("previous-key", "previous-hash", true));

        assertThatThrownBy(() -> service.start(601L, "new-key"))
                .isInstanceOf(EncounterService.Failure.class)
                .satisfies(error -> {
                    var failure = (EncounterService.Failure) error;
                    assertThat(failure.status).isEqualTo(409);
                    assertThat(failure.code).isEqualTo(10009);
                });

        verify(store, never()).updateStarted(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void pastVisitDateCannotStart() {
        when(store.encounter(601L, true)).thenReturn(Optional.of(encounter(201L,
                EncounterStatus.WAITING, RegistrationStatus.BOOKED, VISIT_DATE.minusDays(1))));

        assertThatThrownBy(() -> service.start(601L, "past-key"))
                .isInstanceOf(EncounterService.Failure.class)
                .satisfies(error -> {
                    var failure = (EncounterService.Failure) error;
                    assertThat(failure.status).isEqualTo(409);
                    assertThat(failure.code).isEqualTo(10009);
                    assertThat(failure.getMessage()).contains("已过");
                });
        verify(store, never()).claimEncounterAction(anyLong(), anyString(), anyString(), anyString());
        verify(store, never()).updateStarted(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void futureVisitDateCannotStart() {
        when(store.encounter(601L, true)).thenReturn(Optional.of(encounter(201L,
                EncounterStatus.WAITING, RegistrationStatus.BOOKED, VISIT_DATE.plusDays(1))));

        assertThatThrownBy(() -> service.start(601L, "future-key"))
                .isInstanceOf(EncounterService.Failure.class)
                .satisfies(error -> {
                    var failure = (EncounterService.Failure) error;
                    assertThat(failure.status).isEqualTo(409);
                    assertThat(failure.code).isEqualTo(10009);
                    assertThat(failure.getMessage()).contains("尚未到");
                });
        verify(store, never()).claimEncounterAction(anyLong(), anyString(), anyString(), anyString());
        verify(store, never()).updateStarted(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void todayWaitingEncounterCanStart() {
        when(store.encounter(601L, true)).thenReturn(Optional.of(encounter(201L,
                EncounterStatus.WAITING, RegistrationStatus.BOOKED)));
        when(store.claimEncounterAction(eq(601L), eq("startEncounter"), eq("today-key"), anyString()))
                .thenAnswer(invocation -> new RegistrationStore.EncounterActionClaim(
                        invocation.getArgument(2), invocation.getArgument(3), false));

        var result = service.start(601L, "today-key");

        assertThat(result.status()).isEqualTo(EncounterStatus.IN_PROGRESS);
        verify(store).updateStarted(org.mockito.ArgumentMatchers.any());
        verify(store).completeEncounterAction(601L, "startEncounter");
    }

    @Test
    void inProgressEncounterCanContinueAcrossVisitDate() {
        service = serviceOn(VISIT_DATE.plusDays(2));
        when(store.encounter(601L, true)).thenReturn(Optional.of(encounter(201L,
                EncounterStatus.IN_PROGRESS, RegistrationStatus.CHECKED_IN)));

        var result = service.withWriteLock(601L, encounter -> encounter);

        assertThat(result.status()).isEqualTo(EncounterStatus.IN_PROGRESS);
    }

    @Test
    void invalidStartIdempotencyKeyIsRejectedBeforeLoadingEncounter() {
        assertThatThrownBy(() -> service.start(601L, "invalid key"))
                .isInstanceOf(EncounterService.Failure.class)
                .satisfies(error -> {
                    var failure = (EncounterService.Failure) error;
                    assertThat(failure.status).isEqualTo(400);
                    assertThat(failure.code).isEqualTo(10001);
                });

        verify(store, never()).encounter(anyLong(), org.mockito.ArgumentMatchers.anyBoolean());
        verify(store, never()).updateStarted(org.mockito.ArgumentMatchers.any());
    }

    private static RegistrationStore.EncounterRow encounter(
            long doctorId, EncounterStatus status, RegistrationStatus registrationStatus) {
        return encounter(doctorId, status, registrationStatus, VISIT_DATE);
    }

    private static RegistrationStore.EncounterRow encounter(
            long doctorId, EncounterStatus status, RegistrationStatus registrationStatus,
            LocalDate visitDate) {
        return new RegistrationStore.EncounterRow(601L, 101L, doctorId, 301L, 501L,
                status, registrationStatus, "患者甲", "MR0001", 1,
                visitDate, VisitSlot.MORNING, "全科门诊");
    }

    private static void authenticateDoctor(long doctorId) {
        var user = new CurrentUserDTO(9002L, Role.DOCTOR, null, doctorId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }
}
