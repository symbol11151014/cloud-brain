package com.neuedu.cloudhospital.modules.triage.service;

import com.neuedu.cloudhospital.shared.dto.TriageSummaryDTO;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** 离线演示：由调用方传入同一已授权会话中按时间排序的患者消息，不包含助手回复。 */
public final class OfflineTriageInterview {
    private static final Pattern DURATION = Pattern.compile(
            "(?:[0-9一二两三四五六七八九十几]+个?|半)(?:分钟|小时|天|周|个月|月|年)");
    private static final Pattern NONE = Pattern.compile(
            "(?:没有|无|没了|没有了|没有其他不适|无其他症状)[。！]?");
    private static final Pattern HELP = Pattern.compile("转人工|人工帮助|求救|紧急");

    public record Turn(String reply, Optional<TriageSummaryDTO> summary) {}

    public Turn next(List<String> patientMessages) {
        var messages = patientMessages.stream().map(String::strip).toList();
        if (messages.stream().anyMatch(String::isEmpty)) {
            throw new IllegalArgumentException("消息不能为空");
        }
        if (messages.stream().anyMatch(text -> HELP.matcher(text).find())) {
            return ask("请联系现场工作人员获取人工帮助。离线演示无法代为呼叫。");
        }
        int index = 0;
        String elapsed = null;
        String symptom = "";
        while (index < messages.size()) {
            String text = messages.get(index++);
            var duration = DURATION.matcher(text);
            if (duration.find()) {
                elapsed = duration.group();
                text = text.substring(0, duration.start()) + text.substring(duration.end());
            }
            symptom = text.replaceFirst("^我", "").replaceFirst("[了。！]+$", "").strip();
            if (!symptom.isBlank() && !NONE.matcher(symptom).matches()) {
                break;
            }
            symptom = "";
        }
        if (symptom.isEmpty()) {
            return ask("请描述您最主要的不适。");
        }
        String complaint = messages.get(index - 1);
        var symptoms = new java.util.LinkedHashSet<String>();
        symptoms.add(symptom);
        if (elapsed == null) {
            if (messages.size() == index) {
                return ask("这种不适持续多久了？不确定可以回答“不清楚”。");
            }
            String answer = messages.get(index++);
            var duration = DURATION.matcher(answer);
            elapsed = duration.find() ? duration.group() : null;
            if (elapsed != null) {
                String extra = answer.substring(duration.end()).replaceFirst("^[了，,。 ]+", "");
                if (!extra.isBlank() && !NONE.matcher(extra).matches()) symptoms.add(extra);
            }
        }
        if (messages.size() == index) {
            return ask("还有其他不适吗？没有可以回答“没有”。");
        }
        messages.subList(index, messages.size()).stream()
                .filter(text -> !NONE.matcher(text).matches()).forEach(symptoms::add);
        var summary = new TriageSummaryDTO(null, complaint, List.copyOf(symptoms), elapsed, null);
        return new Turn("请核对您描述的不适：" + String.join("、", symptoms)
                + "；持续时间：" + (elapsed == null ? "不详" : elapsed) + "。", Optional.of(summary));
    }

    private Turn ask(String question) {
        return new Turn(question, Optional.empty());
    }
}
