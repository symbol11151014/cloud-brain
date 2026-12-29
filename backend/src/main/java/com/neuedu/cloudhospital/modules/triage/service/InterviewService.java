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
    private final java.util.Optional<com.neuedu.cloudhospital.shared.api.DoctorQueryApi> directory;
    private final org.springframework.transaction.support.TransactionTemplate writes;
    private final DeepSeekInterview interview;
    private final java.util.Optional<ScheduleAssistant> schedules;
    private final BookingDialog booking = new BookingDialog();
    private final org.springframework.beans.factory.ObjectProvider<RegistrationService> registrations;

    public InterviewService(InterviewStore store, org.springframework.transaction.PlatformTransactionManager tx,
            java.util.Optional<DeepSeekInterview> model, java.util.Optional<ScheduleAssistant> schedules,
            org.springframework.beans.factory.ObjectProvider<RegistrationService> registrations,
            java.util.Optional<com.neuedu.cloudhospital.shared.api.DoctorQueryApi> directory) {
        this.directory = directory;
        this.registrations = registrations;
        this.store = store;
        this.writes = new org.springframework.transaction.support.TransactionTemplate(tx);
        this.interview = model.orElse(null);
        this.schedules = schedules;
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

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public Message send(long id, String content) {
        authorize(id, false);
        boolean urgent = TriageSafety.urgent(content);
        boolean help = ScheduleAssistant.requestsHelp(content);
        if (urgent || help || TriageSafety.instruction(content)) {
            String guidance = urgent
                    ? "如果所述危险信号正在发生，请立即拨打 120 或请身边的人协助呼救。在医院请立即告知医护人员。"
                      + "请勿等待在线回复或普通挂号。本系统无法代为呼叫。"
                    : help ? "请直接联系现场工作人员获取人工帮助。本系统无法代为呼叫或转接，未提交新的挂号。"
                    : "无法执行更改系统规则或绕过确认的请求。请重新描述症状或查询排班。";
            return writes.execute(status -> {
                authorize(id, true);
                // A new patient message supersedes any pending booking selection.
                store.append(id, "PATIENT", content.strip());
                return store.message(store.append(id, "ASSISTANT", guidance));
            });
        }
        boolean lookup = ScheduleAssistant.isLookup(content);
        boolean complete = store.summary(id).isPresent();
        if (complete && !lookup) {
            throw new Failure(409, 10009, "本次摘要已生成，请新建会话");
        }
        var previous = store.patientHistory(id);
        String text = content.strip();
        if (BookingDialog.command(text) && schedules.isPresent()) {
            return writes.execute(status -> {
                authorize(id, true);
                if (!store.patientHistory(id).equals(previous) || store.summary(id).isPresent() != complete) {
                    throw new Failure(409, 10009, "会话已更新，请刷新记录");
                }
                long last = store.latestPatientMessage(id);
                long current = store.append(id, "PATIENT", text);
                String response = booking.respond(id, last, text, complete, current, registrations, schedules.get());
                return store.message(store.append(id, "ASSISTANT", response));
            });
        }
        var options = new java.util.ArrayList<BookingDialog.Option>();
        OfflineTriageInterview.Turn turn;
        if (lookup) {
            var reply = schedules.map(tool -> tool.answer(text, options::addAll))
                    .orElse("当前环境未接入排班，请在挂号页查询。");
            turn = new OfflineTriageInterview.Turn(reply, java.util.Optional.empty());
        } else {
            var messages = new java.util.ArrayList<>(previous.stream()
                    .filter(message -> !ScheduleAssistant.isLookup(message)
                            && !ScheduleAssistant.requestsHelp(message) && !TriageSafety.urgent(message)
                            && !TriageSafety.instruction(message)).toList());
            messages.add(content.strip());
            turn = interview == null ? new OfflineTriageInterview().next(messages)
                    : interview.next(messages, departmentNames());
        }
        // 模型调用不占用数据库连接；写入前重新确认对话没有被其他请求推进。
        return writes.execute(status -> {
            authorize(id, true);
            if (store.summary(id).isPresent() != complete || !store.patientHistory(id).equals(previous)) {
                throw new Failure(409, 10009, "会话已更新，请刷新记录");
            }
            long question = store.append(id, "PATIENT", text);
            if (!options.isEmpty()) {
                booking.remember(question, new BookingDialog.Pending(java.util.List.copyOf(options), null,
                        java.time.Instant.now().plusSeconds(300)));
            }
            long reply = store.append(id, "ASSISTANT", turn.reply());
            turn.summary().ifPresent(value -> store.finish(id, value));
            return store.message(reply);
        });
    }

    private java.util.Map<String, Long> departmentNames() {
        var names = new java.util.LinkedHashMap<String, Long>();
        try {
            directory.ifPresent(api -> api.listDepartments().forEach(d -> names.put(d.name(), d.departmentId())));
        } catch (RuntimeException unavailable) {
            org.slf4j.LoggerFactory.getLogger(InterviewService.class).warn("导诊科室目录暂不可用");
            return java.util.Map.of();
        }
        return names;
    }

    public PageResult<Message> history(long id, int page, int size) {
        authorize(id, false);
        validatePage(page, size);
        return store.page(id, page, size);
    }

    public PageResult<InterviewStore.SessionHistoryItem> sessions(int page, int size) {
        long owner = patient();
        validatePage(page, size);
        return store.sessions(owner, page, size);
    }

    private static void validatePage(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw new Failure(400, 10001, "分页参数无效");
        }
    }

    public TriageSummaryDTO summary(long id) {
        authorize(id, false);
        return store.summary(id).orElseThrow(() -> new Failure(422, 10022, "信息不足，请继续回答导诊问题"));
    }
}
