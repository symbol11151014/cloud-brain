package com.neuedu.cloudhospital.modules.triage.service;

import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.modules.triage.mapper.InterviewStore;
import com.neuedu.cloudhospital.modules.triage.mapper.InterviewStore.Message;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.dto.TriageSummaryDTO;
import com.neuedu.cloudhospital.shared.enums.Role;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile({"mysql", "prod"})
@Transactional(readOnly = true)
public class InterviewService {
    public record Session(Long sessionId, Long patientId) {}

    public static class Failure extends RuntimeException {
        public final int status;
        public final int code;

        public Failure(int status, int code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }
    }

    private final InterviewStore store;
    private final OfflineTriageInterview offline = new OfflineTriageInterview();

    public InterviewService(InterviewStore store) {
        this.store = store;
    }

    private long patient() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof CurrentUserDTO user)) {
            throw new Failure(401, 20001, "请先登录");
        }
        if (user.role() != Role.PATIENT || user.patientId() == null || user.patientId() <= 0) {
            throw new Failure(403, 20003, "仅患者可使用导诊");
        }
        return user.patientId();
    }

    private void authorize(long id, boolean lock) {
        long patient = patient();
        if (id <= 0) {
            throw new Failure(400, 10001, "会话编号无效");
        }
        long owner = store.owner(id, lock).orElseThrow(() -> new Failure(404, 10004, "会话不存在"));
        if (owner != patient) {
            throw new Failure(403, 20003, "无权访问该会话");
        }
    }

    /** 挂号服务用受信患者身份核验导诊会话归属，不能把无效会话降级成直接挂号。 */
    public void verifyOwnership(long sessionId, long patientId) {
        if (sessionId <= 0 || patientId <= 0) {
            throw new Failure(400, 10001, "会话编号或患者编号无效");
        }
        long owner = store.owner(sessionId, false)
                .orElseThrow(() -> new Failure(404, 10004, "导诊会话不存在"));
        if (owner != patientId) {
            throw new Failure(403, 20003, "无权使用该导诊会话挂号");
        }
    }

    @Transactional
    public Session create() {
        long patient = patient();
        return new Session(store.create(patient), patient);
    }

    @Transactional
    public Message send(long id, String content) {
        // 同一会话串行处理，追问和摘要必须基于已提交的上一轮。
        authorize(id, true);
        if (store.summary(id).isPresent()) {
            throw new Failure(409, 10009, "本次摘要已生成，请新建会话");
        }
        store.append(id, "PATIENT", content.strip());
        var turn = offline.next(store.patientHistory(id));
        long reply = store.append(id, "ASSISTANT", turn.reply());
        turn.summary().ifPresent(value -> store.finish(id, value));
        return store.message(reply);
    }

    public PageResult<Message> history(long id, int page, int size) {
        authorize(id, false);
        if (page < 1 || size < 1 || size > 100) {
            throw new Failure(400, 10001, "分页参数无效");
        }
        return store.page(id, page, size);
    }

    public TriageSummaryDTO summary(long id) {
        authorize(id, false);
        return store.summary(id).orElseThrow(() -> new Failure(422, 10022, "信息不足，请继续回答导诊问题"));
    }
}
