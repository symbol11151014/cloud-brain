package com.neuedu.cloudhospital.modules.triage.mapper;

import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.shared.dto.EncounterDTO;
import com.neuedu.cloudhospital.shared.dto.RegistrationDTO;
import com.neuedu.cloudhospital.shared.enums.EncounterStatus;
import com.neuedu.cloudhospital.shared.enums.RegistrationStatus;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
@Profile({"mysql", "prod"})
public class RegistrationStore {
    public record ScheduleSnapshot(long scheduleId, long doctorId, long departmentId, LocalDate visitDate) {}

    public record EncounterRow(
            long encounterId,
            long patientId,
            long doctorId,
            long departmentId,
            long registrationId,
            EncounterStatus status,
            RegistrationStatus registrationStatus) {
        public EncounterDTO toDto() {
            return new EncounterDTO(encounterId, patientId, doctorId, departmentId, registrationId, status);
        }
    }

    public record IdempotencyClaim(String requestHash, Long registrationId) {}
    public record EncounterActionClaim(String requestKey, String requestHash, boolean completed) {}

    private static final RowMapper<EncounterRow> ENCOUNTER = (rs, rowNum) -> new EncounterRow(
            rs.getLong("encounter_id"),
            rs.getLong("patient_id"),
            rs.getLong("doctor_id"),
            rs.getLong("department_id"),
            rs.getLong("registration_id"),
            EncounterStatus.valueOf(rs.getString("encounter_status")),
            RegistrationStatus.valueOf(rs.getString("registration_status")));

    private static final String ENCOUNTER_SELECT = """
            SELECT e.id AS encounter_id, e.patient_id, e.doctor_id, e.department_id,
                   e.registration_id, e.status AS encounter_status,
                   r.status AS registration_status
            FROM base_encounter e
            JOIN triage_registration r ON r.id = e.registration_id
            """;

    private static final RowMapper<RegistrationDTO> REGISTRATION = (rs, rowNum) -> new RegistrationDTO(
            rs.getLong("registration_id"),
            rs.getLong("patient_id"),
            rs.getLong("schedule_id"),
            rs.getLong("encounter_id"),
            RegistrationStatus.valueOf(rs.getString("registration_status")));

    private final JdbcTemplate db;

    public RegistrationStore(JdbcTemplate db) {
        this.db = db;
    }

    public Optional<ScheduleSnapshot> schedule(long scheduleId) {
        return db.query("SELECT id, doctor_id, department_id, visit_date FROM base_schedule WHERE id = ?",
                (rs, rowNum) -> new ScheduleSnapshot(
                        rs.getLong("id"), rs.getLong("doctor_id"), rs.getLong("department_id"),
                        rs.getObject("visit_date", LocalDate.class)),
                scheduleId).stream().findFirst();
    }

    /** Claims a request key inside the caller's transaction; a concurrent duplicate waits for its owner. */
    public IdempotencyClaim claim(long patientId, String requestKey, String requestHash) {
        db.update("""
                INSERT INTO triage_registration_request(patient_id, request_key, request_hash)
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id)
                """, patientId, requestKey, requestHash);
        return db.queryForObject("""
                SELECT request_hash, registration_id
                FROM triage_registration_request
                WHERE patient_id = ? AND request_key = ?
                FOR UPDATE
                """, (rs, rowNum) -> new IdempotencyClaim(
                rs.getString("request_hash"), rs.getObject("registration_id", Long.class)), patientId, requestKey);
    }

    public Optional<RegistrationDTO> registration(long registrationId) {
        return db.query("""
                SELECT r.id AS registration_id, r.patient_id, r.schedule_id,
                       e.id AS encounter_id, r.status AS registration_status
                FROM triage_registration r
                JOIN base_encounter e ON e.registration_id = r.id
                WHERE r.id = ?
                """, REGISTRATION, registrationId).stream().findFirst();
    }

    public boolean registrationExists(long patientId, long scheduleId) {
        Integer count = db.queryForObject("""
                SELECT COUNT(*) FROM triage_registration
                WHERE patient_id = ? AND schedule_id = ?
                """, Integer.class, patientId, scheduleId);
        return count != null && count > 0;
    }

    public long insertRegistration(Long sessionId, long patientId, long scheduleId) {
        return insert("""
                INSERT INTO triage_registration(session_id, patient_id, schedule_id, status, created_at, updated_at)
                VALUES (?, ?, ?, 'BOOKED', ?, ?)
                """, sessionId, patientId, scheduleId, now(), now());
    }

    public long insertEncounter(long registrationId, long patientId, long doctorId, long departmentId) {
        return insert("""
                INSERT INTO base_encounter(
                    registration_id, patient_id, doctor_id, department_id, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'WAITING', ?, ?)
                """, registrationId, patientId, doctorId, departmentId, now(), now());
    }

    public void completeIdempotency(long patientId, String requestKey, long registrationId) {
        int updated = db.update("""
                UPDATE triage_registration_request
                SET registration_id = ?, updated_at = ?
                WHERE patient_id = ? AND request_key = ?
                """, registrationId, now(), patientId, requestKey);
        if (updated != 1) {
            throw new IllegalStateException("Registration idempotency record was not completed");
        }
    }

    public EncounterActionClaim claimEncounterAction(
            long encounterId, String operationId, String requestKey, String requestHash) {
        db.update("""
                INSERT INTO triage_encounter_request(encounter_id, operation_id, request_key, request_hash)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id)
                """, encounterId, operationId, requestKey, requestHash);
        return db.queryForObject("""
                SELECT request_key, request_hash, completed
                FROM triage_encounter_request
                WHERE encounter_id = ? AND operation_id = ?
                FOR UPDATE
                """, (rs, rowNum) -> new EncounterActionClaim(
                rs.getString("request_key"), rs.getString("request_hash"), rs.getBoolean("completed")),
                encounterId, operationId);
    }

    public void completeEncounterAction(long encounterId, String operationId) {
        int updated = db.update("""
                UPDATE triage_encounter_request
                SET completed = TRUE, updated_at = ?
                WHERE encounter_id = ? AND operation_id = ? AND completed = FALSE
                """, now(), encounterId, operationId);
        if (updated != 1) {
            throw new IllegalStateException("Encounter idempotency record was not completed");
        }
    }

    public Optional<EncounterRow> encounter(long encounterId, boolean lock) {
        return db.query(ENCOUNTER_SELECT + " WHERE e.id = ?" + (lock ? " FOR UPDATE" : ""),
                ENCOUNTER, encounterId).stream().findFirst();
    }

    public void updateStarted(EncounterRow current) {
        int registrationUpdated = db.update("""
                UPDATE triage_registration
                SET status = 'CHECKED_IN', checked_in_at = ?, updated_at = ?
                WHERE id = ? AND status = 'BOOKED'
                """, now(), now(), current.registrationId());
        if (registrationUpdated != 1) {
            throw new IllegalStateException("Registration state changed while it was locked");
        }
        int updated = db.update("""
                UPDATE base_encounter
                SET status = 'IN_PROGRESS', started_at = ?, updated_at = ?
                WHERE id = ? AND status = 'WAITING'
                """, now(), now(), current.encounterId());
        if (updated != 1) {
            throw new IllegalStateException("Encounter state changed while it was locked");
        }
    }

    public void updateCompleted(long encounterId) {
        int updated = db.update("""
                UPDATE base_encounter
                SET status = 'COMPLETED', completed_at = ?, updated_at = ?
                WHERE id = ? AND status = 'IN_PROGRESS'
                """, now(), now(), encounterId);
        if (updated != 1) {
            throw new IllegalStateException("Encounter state changed while it was locked");
        }
    }

    public PageResult<EncounterDTO> pageForPatient(
            long patientId, EncounterStatus status, int pageNum, int pageSize) {
        return page("e.patient_id = ?", patientId, status, pageNum, pageSize);
    }

    public PageResult<EncounterDTO> pageForDoctor(
            long doctorId, EncounterStatus status, int pageNum, int pageSize) {
        return page("e.doctor_id = ?", doctorId, status, pageNum, pageSize);
    }

    private PageResult<EncounterDTO> page(
            String ownerPredicate, long ownerId, EncounterStatus status, int pageNum, int pageSize) {
        String where = " WHERE " + ownerPredicate + (status == null ? "" : " AND e.status = ?");
        Object[] params = status == null ? new Object[] {ownerId} : new Object[] {ownerId, status.name()};
        Integer total = db.queryForObject(
                "SELECT COUNT(*) FROM base_encounter e" + where, Integer.class, params);
        var records = db.query(ENCOUNTER_SELECT + where + " ORDER BY e.created_at DESC, e.id DESC LIMIT ? OFFSET ?",
                ENCOUNTER, append(params, pageSize, (pageNum - 1L) * pageSize));
        return new PageResult<>(records.stream().map(EncounterRow::toDto).toList(),
                total == null ? 0 : total, pageNum, pageSize);
    }

    private long insert(String sql, Object... params) {
        var key = new GeneratedKeyHolder();
        db.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, new String[] {"id"});
            for (int index = 0; index < params.length; index++) {
                statement.setObject(index + 1, params[index]);
            }
            return statement;
        }, key);
        if (key.getKey() == null) {
            throw new IllegalStateException("Database did not return the generated identifier");
        }
        return key.getKey().longValue();
    }

    private static Object[] append(Object[] params, Object first, Object second) {
        Object[] result = new Object[params.length + 2];
        System.arraycopy(params, 0, result, 0, params.length);
        result[params.length] = first;
        result[params.length + 1] = second;
        return result;
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.ofHours(8));
    }
}
