package com.neuedu.cloudhospital.modules.triage.mapper;

import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.shared.dto.EncounterDTO;
import com.neuedu.cloudhospital.shared.dto.EncounterQueueItemDTO;
import com.neuedu.cloudhospital.shared.dto.RegistrationDTO;
import com.neuedu.cloudhospital.shared.enums.EncounterStatus;
import com.neuedu.cloudhospital.shared.enums.RegistrationStatus;
import com.neuedu.cloudhospital.shared.enums.VisitSlot;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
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
            RegistrationStatus registrationStatus,
            String patientName,
            String medicalRecordNo,
            int queueNumber,
            LocalDate visitDate,
            VisitSlot timeSlot,
            String departmentName) {
        public EncounterDTO toDto() {
            return new EncounterDTO(encounterId, patientId, doctorId, departmentId, registrationId, status);
        }

        public EncounterQueueItemDTO toQueueItem() {
            return new EncounterQueueItemDTO(encounterId, patientId, doctorId, departmentId, registrationId,
                    patientName, medicalRecordNo, queueNumber, departmentName, visitDate, timeSlot, status);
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
            RegistrationStatus.valueOf(rs.getString("registration_status")),
            rs.getString("patient_name"),
            rs.getString("medical_record_no"),
            rs.getInt("queue_number"),
            rs.getObject("visit_date", LocalDate.class),
            VisitSlot.valueOf(rs.getString("time_slot")),
            rs.getString("department_name"));

    private static final String ENCOUNTER_SELECT = """
            SELECT e.id AS encounter_id, e.patient_id, e.doctor_id, e.department_id,
                   e.registration_id, e.status AS encounter_status,
                   r.status AS registration_status, r.patient_name, r.medical_record_no,
                   r.queue_number, s.visit_date, s.time_slot, d.name AS department_name
            FROM base_encounter e
            JOIN triage_registration r ON r.id = e.registration_id
            JOIN base_schedule s ON s.id = r.schedule_id
            JOIN base_department d ON d.id = e.department_id
            """;

    private static final RowMapper<RegistrationDTO> REGISTRATION = (rs, rowNum) -> new RegistrationDTO(
            rs.getLong("registration_id"),
            rs.getLong("patient_id"),
            rs.getLong("schedule_id"),
            rs.getLong("encounter_id"),
            rs.getObject("session_id", Long.class),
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
                       e.id AS encounter_id, r.session_id, r.status AS registration_status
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

    public int nextQueueNumber(long scheduleId) {
        // reserve() holds the schedule row lock through commit, serializing queue number assignment.
        List<Integer> last = db.query("""
                        SELECT queue_number FROM triage_registration
                        WHERE schedule_id = ? ORDER BY queue_number DESC LIMIT 1 FOR UPDATE
                        """,
                (rs, rowNum) -> rs.getInt("queue_number"), scheduleId);
        return last.isEmpty() ? 1 : last.get(0) + 1;
    }

    public long insertRegistration(
            Long sessionId, long patientId, long scheduleId, String patientName,
            String medicalRecordNo, int queueNumber) {
        return insert("""
                INSERT INTO triage_registration(
                    session_id, patient_id, schedule_id, patient_name, medical_record_no,
                    queue_number, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, 'BOOKED', ?, ?)
                """, sessionId, patientId, scheduleId, patientName, medicalRecordNo, queueNumber, now(), now());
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

    public PageResult<EncounterQueueItemDTO> pageForPatient(
            long patientId, EncounterStatus status, LocalDate visitDate, int pageNum, int pageSize) {
        return page("e.patient_id = ?", patientId, status, visitDate, false, pageNum, pageSize);
    }

    public PageResult<EncounterQueueItemDTO> pageForDoctor(
            long doctorId, EncounterStatus status, LocalDate visitDate, int pageNum, int pageSize) {
        return page("e.doctor_id = ?", doctorId, status, visitDate, true, pageNum, pageSize);
    }

    private PageResult<EncounterQueueItemDTO> page(
            String ownerPredicate, long ownerId, EncounterStatus status, LocalDate visitDate,
            boolean doctorQueue, int pageNum, int pageSize) {
        StringBuilder where = new StringBuilder(" WHERE ").append(ownerPredicate);
        List<Object> params = new ArrayList<>();
        params.add(ownerId);
        if (status != null) {
            where.append(" AND e.status = ?");
            params.add(status.name());
        }
        if (visitDate != null) {
            where.append(" AND s.visit_date = ?");
            params.add(visitDate);
        }
        Integer total = db.queryForObject("""
                SELECT COUNT(*)
                FROM base_encounter e
                JOIN triage_registration r ON r.id = e.registration_id
                JOIN base_schedule s ON s.id = r.schedule_id
                """ + where, Integer.class, params.toArray());
        String order = doctorQueue && status == EncounterStatus.WAITING
                ? " ORDER BY s.visit_date ASC, FIELD(s.time_slot, 'MORNING', 'AFTERNOON', 'EVENING'), r.queue_number ASC"
                : " ORDER BY e.created_at DESC, e.id DESC";
        var records = db.query(ENCOUNTER_SELECT + where + order + " LIMIT ? OFFSET ?",
                ENCOUNTER, append(params.toArray(), pageSize, (pageNum - 1L) * pageSize));
        return new PageResult<>(records.stream().map(EncounterRow::toQueueItem).toList(),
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

    private static Object[] append(Object[] params, Object... extra) {
        Object[] result = new Object[params.length + extra.length];
        System.arraycopy(params, 0, result, 0, params.length);
        System.arraycopy(extra, 0, result, params.length, extra.length);
        return result;
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.ofHours(8));
    }
}
