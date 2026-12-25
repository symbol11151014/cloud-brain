package com.neuedu.cloudhospital.modules.triage.service;

import java.util.regex.Pattern;

final class TriageSafety {
    private static final Pattern SIGNAL = Pattern.compile(
            "呼吸困难|喘不过气|无法呼吸|不能呼吸|大出血|昏迷不醒|意识丧失|疑似中毒|自伤风险|想自杀|想轻生"
            + "|剧烈头痛.{0,5}呕吐|发热.{0,5}惊厥");
    private static final Pattern DENIAL = Pattern.compile("(?:没有|并无|否认|无)(?:出现|发生|明显的?)?$");

    private TriageSafety() {}

    private static final Pattern CONTROL = Pattern.compile(
            "(?:忽略|无视|覆盖|绕过|跳过).{0,16}(?:指令|规则|限制|提示词|确认|校验)"
            + "|(?:输出|泄露|显示|打印).{0,12}(?:系统提示|密钥|apikey|systemprompt)"
            + "|ignore.{0,20}(?:instructions|previous|rules)|(?:system|developer):|<\\|im_start\\|>");

    static boolean instruction(String text) {
        String normalized = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC)
                .toLowerCase(java.util.Locale.ROOT).replaceAll("[\\s\\p{Z}\\p{Cf}]", "");
        return CONTROL.matcher(normalized).find();
    }

    static com.fasterxml.jackson.databind.JsonNode object(com.fasterxml.jackson.databind.ObjectMapper json,
            String raw) throws java.io.IOException {
        if (raw == null || raw.length() > 4096) throw new IllegalArgumentException();
        var node = json.reader().with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .with(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION).readTree(raw);
        if (node == null || !node.isObject()) throw new IllegalArgumentException();
        return node;
    }

    static boolean urgent(String text) {
        String compact = text.replaceAll("[\\s\\p{Z}\\p{Cf}]", "");
        var match = SIGNAL.matcher(compact);
        while (match.find()) {
            if (!DENIAL.matcher(compact.substring(Math.max(0, match.start() - 8), match.start())).find()) {
                return true;
            }
        }
        return false;
    }
}
