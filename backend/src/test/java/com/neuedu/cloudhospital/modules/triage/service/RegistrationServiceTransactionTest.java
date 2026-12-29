package com.neuedu.cloudhospital.modules.triage.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.modules.base.entity.BaseSchedule;
import com.neuedu.cloudhospital.modules.base.mapper.BaseScheduleMapper;
import com.neuedu.cloudhospital.modules.base.service.ScheduleQuotaService;
import com.neuedu.cloudhospital.modules.base.service.impl.ScheduleQuotaServiceImpl;
import com.neuedu.cloudhospital.modules.triage.mapper.RegistrationStore;
import com.neuedu.cloudhospital.shared.api.DoctorQueryApi;
import com.neuedu.cloudhospital.shared.api.PatientQueryApi;
import com.neuedu.cloudhospital.shared.dto.DoctorDTO;
import com.neuedu.cloudhospital.shared.dto.PatientDTO;
import com.neuedu.cloudhospital.shared.dto.RegistrationDTO;
import com.neuedu.cloudhospital.shared.enums.Gender;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 验证号源扣减与挂号写入同事务回滚，并发抢最后一个号时只允许一个请求成功。 */
class RegistrationServiceTransactionTest {
    private static final long SCHEDULE_ID = 401L;

    @Test
    void registrationWriteFailureRollsBackReservedQuota() {
        TestDatabase database = database(1);
        RegistrationStore store = mock(RegistrationStore.class);
        PatientQueryApi patients = mock(PatientQueryApi.class);
        DoctorQueryApi doctors = mock(DoctorQueryApi.class);
        InterviewService interviews = mock(InterviewService.class);
        stubBooking(store, patients, doctors);
        when(store.nextQueueNumber(SCHEDULE_ID)).thenReturn(1);
        doThrow(new IllegalStateException("模拟就诊写入前的数据库故障"))
                .when(store).insertRegistration(isNull(), eq(101L), eq(SCHEDULE_ID), anyString(), anyString(), eq(1));

        RegistrationService service = new RegistrationService(
                store, database.quota(), patients, doctors, interviews);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> database.transactions().execute(status -> {
                    RegistrationServiceTest.authenticatePatient(101L);
                    return service.create("401", null, true, "rollback-key");
                }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("模拟就诊写入前");

        assertThat(database.remaining()).isEqualTo(1);
    }

    @Test
    void expiredScheduleUsesSharedQuotaRuleAndDoesNotWriteRegistrationOrEncounter() {
        TestDatabase database = database(1);
        RegistrationStore store = mock(RegistrationStore.class);
        PatientQueryApi patients = mock(PatientQueryApi.class);
        DoctorQueryApi doctors = mock(DoctorQueryApi.class);
        BaseScheduleMapper schedules = mock(BaseScheduleMapper.class);
        InterviewService interviews = mock(InterviewService.class);
        stubBooking(store, patients, doctors);
        when(store.schedule(SCHEDULE_ID)).thenReturn(Optional.of(new RegistrationStore.ScheduleSnapshot(
                SCHEDULE_ID, 201L, 301L, LocalDate.now(ZoneId.of("Asia/Shanghai")).minusDays(1))));
        BaseSchedule expired = new BaseSchedule();
        expired.setId(SCHEDULE_ID);
        expired.setDoctorId(201L);
        expired.setDepartmentId(301L);
        expired.setQuota(1);
        expired.setRemainingQuota(1);
        expired.setVisitDate(LocalDate.now(ZoneId.of("Asia/Shanghai")).minusDays(1));
        expired.setTimeSlot("MORNING");
        when(schedules.selectById(SCHEDULE_ID)).thenReturn(expired);
        ScheduleQuotaService sharedQuota = new ScheduleQuotaServiceImpl(schedules);
        RegistrationService service = new RegistrationService(
                store, sharedQuota, patients, doctors, interviews);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> database.transactions().execute(status -> {
                    RegistrationServiceTest.authenticatePatient(101L);
                    return service.create("401", null, true, "expired-key");
                }))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> {
                    var error = ((BizException) ex).errorCode();
                    assertThat(error).isEqualTo(ErrorCode.UNPROCESSABLE);
                    assertThat(error.status().value()).isEqualTo(422);
                    assertThat(error.code()).isEqualTo(10022);
                });

        assertThat(database.remaining()).isEqualTo(1);
        verify(schedules, org.mockito.Mockito.never()).decreaseRemaining(SCHEDULE_ID);
        verify(store, org.mockito.Mockito.never()).nextQueueNumber(anyLong());
        verify(store, org.mockito.Mockito.never()).insertRegistration(
                any(), anyLong(), anyLong(), anyString(), anyString(), anyInt());
        verify(store, org.mockito.Mockito.never()).insertEncounter(anyLong(), anyLong(), anyLong(), anyLong());
    }

    @Test
    void concurrentRequestsForLastSlotHaveOnlyOneWinner() throws Exception {
        TestDatabase database = database(1);
        RegistrationStore store = mock(RegistrationStore.class);
        PatientQueryApi patients = mock(PatientQueryApi.class);
        DoctorQueryApi doctors = mock(DoctorQueryApi.class);
        InterviewService interviews = mock(InterviewService.class);
        stubBooking(store, patients, doctors);
        when(patients.getPatient(anyLong())).thenAnswer(invocation -> patient(invocation.getArgument(0)));
        when(store.nextQueueNumber(SCHEDULE_ID)).thenReturn(1);
        when(store.insertRegistration(any(), anyLong(), anyLong(), anyString(), anyString(), anyInt()))
                .thenReturn(501L);
        when(store.insertEncounter(anyLong(), anyLong(), anyLong(), anyLong())).thenReturn(601L);
        when(store.registration(anyLong())).thenAnswer(invocation -> Optional.of(new RegistrationDTO(
                invocation.getArgument(0), 101L, SCHEDULE_ID, 601L, null,
                com.neuedu.cloudhospital.shared.enums.RegistrationStatus.BOOKED)));
        RegistrationService service = new RegistrationService(
                store, database.quota(), patients, doctors, interviews);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> submit(service, database.transactions(), 101L, "race-a", ready, start));
            var second = executor.submit(() -> submit(service, database.transactions(), 102L, "race-b", ready, start));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            Object one = first.get(10, TimeUnit.SECONDS);
            Object two = second.get(10, TimeUnit.SECONDS);

            assertThat(java.util.List.of(one, two).stream()
                    .filter(RegistrationDTO.class::isInstance)).hasSize(1);
            assertThat(java.util.List.of(one, two).stream()
                    .filter(BizException.class::isInstance)
                    .map(BizException.class::cast)
                    .map(BizException::errorCode))
                    .containsExactly(ErrorCode.CONFLICT);
            assertThat(database.remaining()).isZero();
            verify(store, times(1)).insertRegistration(
                    any(), anyLong(), eq(SCHEDULE_ID), anyString(), anyString(), anyInt());
        } finally {
            executor.shutdownNow();
        }
    }

    private static Object submit(
            RegistrationService service,
            TransactionTemplate transactions,
            long patientId,
            String requestKey,
            CountDownLatch ready,
            CountDownLatch start) throws Exception {
        try {
            RegistrationServiceTest.authenticatePatient(patientId);
            ready.countDown();
            start.await();
            return transactions.execute(status -> service.create("401", null, true, requestKey));
        } catch (BizException ex) {
            return ex;
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }

    private static void stubBooking(RegistrationStore store, PatientQueryApi patients, DoctorQueryApi doctors) {
        when(store.claim(anyLong(), anyString(), anyString())).thenAnswer(invocation ->
                new RegistrationStore.IdempotencyClaim(invocation.getArgument(2), null));
        when(patients.getPatient(101L)).thenReturn(patient(101L));
        when(patients.getPatient(102L)).thenReturn(patient(102L));
        when(store.registrationExists(anyLong(), eq(SCHEDULE_ID))).thenReturn(false);
        when(store.schedule(SCHEDULE_ID)).thenReturn(Optional.of(new RegistrationStore.ScheduleSnapshot(
                SCHEDULE_ID, 201L, 301L, LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1))));
        when(doctors.getDoctor(201L)).thenReturn(new DoctorDTO(201L, "医生甲", 301L, "主治医师", "全科"));
    }

    private static PatientDTO patient(long patientId) {
        return new PatientDTO(patientId, "MR" + patientId, "患者甲", Gender.UNKNOWN, LocalDate.of(2000, 1, 1));
    }

    private static TestDatabase database(int remaining) {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:registration-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        JdbcTemplate db = new JdbcTemplate(source);
        db.execute("CREATE TABLE base_schedule (id BIGINT PRIMARY KEY, quota INT NOT NULL, remaining_quota INT NOT NULL)");
        db.update("INSERT INTO base_schedule(id, quota, remaining_quota) VALUES (?, ?, ?)",
                SCHEDULE_ID, remaining, remaining);

        ScheduleQuotaService quota = new ScheduleQuotaService() {
            @Override
            public int reserve(Long scheduleId) {
                int updated = db.update("UPDATE base_schedule SET remaining_quota = remaining_quota - 1 "
                        + "WHERE id = ? AND remaining_quota > 0", scheduleId);
                if (updated != 1) {
                    throw BizException.conflict("该排班号源已约满");
                }
                return remaining(scheduleId);
            }

            @Override
            public int release(Long scheduleId) {
                int updated = db.update("UPDATE base_schedule SET remaining_quota = remaining_quota + 1 "
                        + "WHERE id = ? AND remaining_quota < quota", scheduleId);
                if (updated != 1) {
                    throw BizException.conflict("该排班无号源可释放");
                }
                return remaining(scheduleId);
            }

            @Override
            public int remaining(Long scheduleId) {
                Integer value = db.queryForObject("SELECT remaining_quota FROM base_schedule WHERE id = ?",
                        Integer.class, scheduleId);
                return value == null ? 0 : value;
            }
        };
        TransactionTemplate transactions = new TransactionTemplate(new DataSourceTransactionManager(source));
        return new TestDatabase(db, quota, transactions);
    }

    private record TestDatabase(
            JdbcTemplate db, ScheduleQuotaService quota, TransactionTemplate transactions) {
        int remaining() {
            Integer value = db.queryForObject("SELECT remaining_quota FROM base_schedule WHERE id = ?",
                    Integer.class, SCHEDULE_ID);
            return value == null ? 0 : value;
        }
    }
}

