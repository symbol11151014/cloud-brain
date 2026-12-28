package com.neuedu.cloudhospital.modules.prescription.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Parses the JSON array requested from a model, tolerating common Markdown and prose wrappers. */
final class ModelResponseParser {
    private ModelResponseParser() {}

    static JsonNode parseArray(String response, ObjectMapper json) throws JsonProcessingException {
        if (response == null || response.isBlank())
            throw new IllegalArgumentException("Model response is empty");

        String candidate = stripFence(response.trim());
        JsonNode direct = tryReadArray(candidate, json);
        if (direct != null) return direct;

        String array = firstArray(candidate);
        if (array == null) throw new IllegalArgumentException("Model response does not contain a JSON array");
        JsonNode parsed = json.readTree(array);
        if (parsed == null || !parsed.isArray())
            throw new IllegalArgumentException("Model response is not a JSON array");
        return parsed;
    }

    private static JsonNode tryReadArray(String text, ObjectMapper json) {
        if (!text.startsWith("[")) return null;
        try {
            JsonNode parsed = json.readTree(text);
            return parsed != null && parsed.isArray() ? parsed : null;
        } catch (JsonProcessingException ignored) {
            return null;
        }
    }

    private static String stripFence(String text) {
        if (!text.startsWith("```")) return text;
        int firstLine = text.indexOf('\n');
        if (firstLine < 0) return text;
        int closingFence = text.lastIndexOf("```");
        if (closingFence <= firstLine) return text.substring(firstLine + 1).trim();
        return text.substring(firstLine + 1, closingFence).trim();
    }

    private static String firstArray(String text) {
        int start = -1;
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (inString) {
                if (escaped) escaped = false;
                else if (ch == '\\') escaped = true;
                else if (ch == '"') inString = false;
                continue;
            }
            if (ch == '"') {
                inString = true;
            } else if (ch == '[') {
                if (depth == 0) start = i;
                depth++;
            } else if (ch == ']' && depth > 0) {
                depth--;
                if (depth == 0) return text.substring(start, i + 1);
            }
        }
        return null;
    }
}
