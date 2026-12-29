package com.neuedu.cloudhospital.modules.triage.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.shared.dto.TriageSummaryDTO;
import java.time.*;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
@Profile({"mysql", "prod"})
public class InterviewStore {
    public record Message(Long messageId, Long sessionId, String sender, String content, OffsetDateTime createdAt) {}
    public record SessionHistoryItem(Long sessionId, OffsetDateTime createdAt, String status, String chiefComplaint) {}
    private static final ZoneOffset SHANGHAI = ZoneOffset.ofHours(8);
    private static final RowMapper<Message> MESSAGE = (rs, i) -> new Message(
            rs.getLong("id"), rs.getLong("session_id"), rs.getString("sender"),
            rs.getString("content"), rs.getObject("created_at", LocalDateTime.class).atOffset(SHANGHAI));

    private final JdbcTemplate db;
    private final ObjectMapper json;

    public InterviewStore(JdbcTemplate db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    private long insert(String sql, Object... values) {
        var keys = new GeneratedKeyHolder();
        db.update(connection -> {
            var statement = connection.prepareStatement(sql, new String[]{"id"});
            for (int i = 0; i < values.length; i++) {
                statement.setObject(i + 1, values[i]);
            }
            return statement;
        }, keys);
        return Objects.requireNonNull(keys.getKey()).longValue();
    }

    public long create(long patient) {
        return insert("INSERT INTO triage_session(patient_id, created_at) VALUES (?, ?)",
                patient, LocalDateTime.now(SHANGHAI));
    }

    public Optional<Long> owner(long session, boolean lock) {
        return db.queryForList("SELECT patient_id FROM triage_session WHERE id=?" +
                (lock ? " FOR UPDATE" : ""), Long.class, session).stream().findFirst();
    }

    public long append(long session, String sender, String content) {
        return insert("INSERT INTO triage_message(session_id, sender, content, created_at) VALUES (?,?,?,?)",
                session, sender, content, LocalDateTime.now(SHANGHAI));
    }

    public Message message(long id) {
        return db.queryForObject("SELECT * FROM triage_message WHERE id=?", MESSAGE, id);
    }

    public long latestPatientMessage(long session) {
        return db.queryForObject("SELECT COALESCE(MAX(id),0) FROM triage_message WHERE session_id=? AND sender='PATIENT'",
                Long.class, session);
    }

    public List<String> patientHistory(long session) {
        return db.queryForList("SELECT content FROM triage_message WHERE session_id=? " +
                "AND sender='PATIENT' ORDER BY created_at,id", String.class, session);
    }

    public PageResult<SessionHistoryItem> sessions(long patient, int page, int size) {
        int total = db.queryForObject("SELECT COUNT(*) FROM triage_session WHERE patient_id=?", Integer.class, patient);
        var records = db.query("""
                SELECT s.id, s.created_at, s.status, LEFT(t.chief_complaint, 100) AS preview
                FROM triage_session s LEFT JOIN triage_summary t ON t.session_id = s.id
                WHERE s.patient_id = ?
                ORDER BY s.created_at DESC, s.id DESC LIMIT ? OFFSET ?
                """, (rs, i) -> new SessionHistoryItem(rs.getLong("id"),
                rs.getObject("created_at", LocalDateTime.class).atOffset(SHANGHAI),
                rs.getString("status"), rs.getString("preview")), patient, size, (page - 1L) * size);
        return new PageResult<>(records, total, page, size);
    }

    public PageResult<Message> page(long session, int page, int size) {
        int total = db.queryForObject("SELECT COUNT(*) FROM triage_message WHERE session_id=?", Integer.class, session);
        var records = db.query("SELECT * FROM triage_message WHERE session_id=? " +
                "ORDER BY created_at,id LIMIT ? OFFSET ?", MESSAGE, session, size, (page - 1L) * size);
        return new PageResult<>(records, total, page, size);
    }

    public void finish(long session, TriageSummaryDTO summary) {
        String slots = String.join(",", Collections.nCopies(summary.symptoms().size(), "?"));
        var params = new ArrayList<Object>();
        params.add(session);
        params.add(summary.chiefComplaint());
        params.add(summary.duration());
        params.add(summary.recommendedDepartmentId());
        params.addAll(summary.symptoms());
        db.update("INSERT INTO triage_summary(session_id, chief_complaint, duration, recommended_department_id, symptoms) " +
                "VALUES (?,?,?,?,JSON_ARRAY(" + slots + "))", params.toArray());
        db.update("UPDATE triage_session SET status='SUMMARIZED' WHERE id=?", session);
    }

    public Optional<TriageSummaryDTO> summary(long session) {
        return db.query("SELECT * FROM triage_summary WHERE session_id=?", (rs, i) -> {
            try {
                var symptoms = json.readValue(rs.getString("symptoms"), String[].class);
                return new TriageSummaryDTO(null, rs.getString("chief_complaint"), List.of(symptoms),
                        rs.getString("duration"), rs.getObject("recommended_department_id", Long.class));
            } catch (JsonProcessingException ex) {
                throw new IllegalStateException("导诊摘要格式异常");
            }
        }, session).stream().findFirst();
    }
}
