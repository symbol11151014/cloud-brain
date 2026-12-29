package com.neuedu.cloudhospital.modules.triage.service;

import com.neuedu.cloudhospital.shared.dto.ScheduleDTO;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.beans.factory.ObjectFactory;

final class BookingDialog {
    record Option(ScheduleDTO schedule, String department, String doctor, String period) {
        String label() {
            return department + " " + doctor + " " + schedule.visitDate() + " " + period;
        }
    }

    record Pending(List<Option> options, Option chosen, Instant expires) {}
    private static final Pattern SELECT = Pattern.compile(
            "(?:请)?(?:就选|选|帮我选|帮我挂|我要选)?第([一二三四五六1-6])(?:个|位)(?:就行|吧|就好)?[。！!]?");
    private static final String CONFIRM = "确认挂号";
    private static final String CANCEL = "放弃本次选择";
    private static final String RETRY = "没有有效的待选排班，请重新查号。";
    // Only the latest patient message can authorize a transition. Eviction fails closed.
    private final LinkedHashMap<Long, Pending> pending = new LinkedHashMap<>();

    static boolean command(String text) {
        return CONFIRM.equals(text) || CANCEL.equals(text) || SELECT.matcher(text).matches();
    }

    synchronized void remember(long reply, Pending state) {
        if (pending.size() >= 2048) pending.remove(pending.keySet().iterator().next());
        pending.put(reply, state);
    }

    String respond(long session, long previous, String text, boolean summarized, long replyKey,
                   ObjectFactory<RegistrationService> registrations, ScheduleAssistant assistant) {
        Pending state;
        synchronized (this) {
            state = pending.get(previous);
        }
        if (state == null || !Instant.now().isBefore(state.expires())) return RETRY;
        if (CANCEL.equals(text)) return "已放弃本次选择，未提交挂号。";
        if (CONFIRM.equals(text)) {
            var chosen = state.chosen();
            if (chosen == null) return "尚未选择排班，请重新查号后先选择医生。";
            if (!assistant.stillAvailable(chosen)) return "排班已变化或无余号，未提交挂号，请重新查号。";
            try {
                var result = registrations.getObject().create(chosen.schedule().scheduleId().toString(),
                        summarized ? Long.toString(session) : null, true, "triage-confirm-" + previous);
                return "挂号成功：" + chosen.label() + "。挂号编号：" + result.registrationId()
                        + "，就诊编号：" + result.encounterId() + "。";
            } catch (RegistrationService.Failure ex) {
                // Propagate out of the shared transaction so the failed confirmation rolls back.
                throw new InterviewService.Failure(ex.status, ex.code, ex.getMessage());
            }
        }
        var selection = SELECT.matcher(text);
        if (!selection.matches()) return RETRY;
        int index = "一二三四五六123456".indexOf(selection.group(1)) % 6;
        if (index >= state.options().size()) return "序号超出范围，请重新查号。";
        var chosen = state.options().get(index);
        remember(replyKey, new Pending(state.options(), chosen, state.expires()));
        return "请核对：" + chosen.label() + (summarized ? "（关联导诊摘要）" : "（直接挂号，不含导诊摘要）")
                + "。尚未扣号，请回复“确认挂号”或“放弃本次选择”。";
    }
}
