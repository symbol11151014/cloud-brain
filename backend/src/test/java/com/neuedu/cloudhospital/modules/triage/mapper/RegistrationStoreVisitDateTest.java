package com.neuedu.cloudhospital.modules.triage.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class RegistrationStoreVisitDateTest {
    private RegistrationStore store;

    @BeforeEach
    void setUp() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:visit-date-" + System.nanoTime() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        JdbcTemplate db = new JdbcTemplate(dataSource);

        db.execute("CREATE TABLE base_schedule(id BIGINT PRIMARY KEY, visit_date DATE, time_slot VARCHAR(16))");
        db.execute("""
                CREATE TABLE triage_registration(
                    id BIGINT PRIMARY KEY, patient_id BIGINT, schedule_id BIGINT,
                    patient_name VARCHAR(64), medical_record_no VARCHAR(64),
                    queue_number INT, status VARCHAR(32))
                """);
        db.execute("CREATE TABLE base_department(id BIGINT PRIMARY KEY, name VARCHAR(64))");
        db.execute("""
                CREATE TABLE base_encounter(
                    id BIGINT PRIMARY KEY, registration_id BIGINT, patient_id BIGINT,
                    doctor_id BIGINT, department_id BIGINT, status VARCHAR(32), created_at TIMESTAMP)
                """);

        db.update("INSERT INTO base_department(id,name) VALUES(301,'全科门诊')");
        db.update("INSERT INTO base_schedule(id,visit_date,time_slot) VALUES(401,'2027-01-05','MORNING')");
        db.update("INSERT INTO base_schedule(id,visit_date,time_slot) VALUES(402,'2027-01-06','MORNING')");
        db.update("""
                INSERT INTO triage_registration
                    (id,patient_id,schedule_id,patient_name,medical_record_no,queue_number,status)
                VALUES(1,101,401,'患者甲','MR0001',1,'BOOKED'),
                      (2,101,402,'患者甲','MR0001',1,'BOOKED')
                """);
        db.update("""
                INSERT INTO base_encounter
                    (id,registration_id,patient_id,doctor_id,department_id,status,created_at)
                VALUES(1,1,101,201,301,'WAITING','2027-01-05 10:00:00'),
                      (2,2,101,201,301,'WAITING','2027-01-06 10:00:00')
                """);

        store = new RegistrationStore(db);
    }

    @Test
    void filtersRecordsAndTotalByVisitDate() {
        var page = store.pageForDoctor(201L, null, LocalDate.of(2027, 1, 5), 1, 20);

        assertThat(page.total()).isEqualTo(1);
        assertThat(page.records()).hasSize(1);
        assertThat(page.records().get(0).encounterId()).isEqualTo(1);
        assertThat(page.records().get(0).visitDate()).isEqualTo(LocalDate.of(2027, 1, 5));
    }

    @Test
    void omittingVisitDateKeepsAllDates() {
        var page = store.pageForDoctor(201L, null, null, 1, 20);

        assertThat(page.total()).isEqualTo(2);
        assertThat(page.records()).hasSize(2);
    }
}
