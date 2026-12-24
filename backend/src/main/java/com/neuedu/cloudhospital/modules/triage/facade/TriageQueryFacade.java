package com.neuedu.cloudhospital.modules.triage.facade;

import com.neuedu.cloudhospital.modules.triage.mapper.InterviewStore;
import com.neuedu.cloudhospital.modules.triage.service.InterviewService.Failure;
import com.neuedu.cloudhospital.shared.api.TriageQueryApi;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.dto.TriageSummaryDTO;
import com.neuedu.cloudhospital.shared.enums.Role;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "prod"})
public class TriageQueryFacade implements TriageQueryApi {
    private final JdbcTemplate db;
    private final InterviewStore interviews;

    public TriageQueryFacade(JdbcTemplate db, InterviewStore interviews) {
        this.db = db;
        this.interviews = interviews;
    }

    private record Link(long doctor, long patient, Long registeredPatient, Long session) {}

    @Override
    @Transactional(readOnly = true)
    public Optional<TriageSummaryDTO> findSummary(Long encounterId) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof CurrentUserDTO user)) {
            throw new Failure(401, 20001, "请先登录");
        }
        if (user.role() != Role.DOCTOR || user.doctorId() == null || user.doctorId() <= 0) {
            throw new Failure(403, 20003, "仅接诊医生可查看摘要");
        }
        if (encounterId == null || encounterId <= 0) {
            throw new Failure(400, 10001, "就诊编号无效");
        }

        // 保留就诊行，区分就诊不存在、挂号关联异常和直接挂号。
        var link = db.query("""
                SELECT e.doctor_id, e.patient_id, r.patient_id AS registered_patient, r.session_id
                FROM base_encounter e LEFT JOIN triage_registration r ON r.id = e.registration_id
                WHERE e.id = ?
                """, (rs, i) -> new Link(rs.getLong("doctor_id"), rs.getLong("patient_id"),
                rs.getObject("registered_patient", Long.class), rs.getObject("session_id", Long.class)),
                encounterId).stream().findFirst().orElseThrow(() -> new Failure(404, 10004, "就诊不存在"));
        if (link.doctor() != user.doctorId()) {
            throw new Failure(403, 20003, "无权访问该就诊");
        }
        if (link.registeredPatient() == null || link.registeredPatient() != link.patient()) {
            throw new Failure(409, 10009, "就诊与挂号关联异常");
        }
        if (link.session() == null) {
            return Optional.empty();
        }
        if (!interviews.owner(link.session(), false).filter(id -> id == link.patient()).isPresent()) {
            throw new Failure(409, 10009, "挂号与导诊会话关联异常");
        }
        return interviews.summary(link.session()).map(s -> new TriageSummaryDTO(encounterId,
                s.chiefComplaint(), s.symptoms(), s.duration(), s.recommendedDepartmentId()));
    }
}
