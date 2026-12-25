package com.neuedu.cloudhospital.modules.triage.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeepSeekInterviewTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void sendsChatCompletionsAndReadsSummary() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            var request = json.readTree(exchange.getRequestBody());
            assertEquals("Bearer local-test", exchange.getRequestHeaders().getFirst("Authorization"));
            assertEquals("disabled", request.at("/thinking/type").asText());
            assertEquals("json_object", request.at("/response_format/type").asText());
            assertFalse(request.toString().contains("13800000000"));
            String content = json.writeValueAsString(Map.of("action", "DONE", "chief", "鼻塞",
                    "duration", "三天", "symptoms", List.of("鼻塞")));
            byte[] body = json.writeValueAsBytes(Map.of("id", "test", "model", "deepseek-flash",
                    "created", 1, "choices", List.of(Map.of("index", 0, "finish_reason", "stop",
                    "message", Map.of("role", "assistant", "content", content)))));
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            var client = DeepSeekInterview.client(json, "local-test", "deepseek-flash",
                    "http://127.0.0.1:" + server.getAddress().getPort());
            var result = new DeepSeekInterview(json, client).next(List.of("鼻塞三天，无其他症状 13800000000"));
            assertEquals("鼻塞", result.summary().orElseThrow().chiefComplaint());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void choosesFollowUp() {
        var ai = new DeepSeekInterview(json, text -> "{\"action\":\"OTHER\"}");
        assertTrue(ai.next(List.of("鼻塞")).reply().contains("其他"));
    }

    @Test
    void rejectsInventedSymptomsAndFallsBackOnFailure() {
        var input = List.of("鼻塞");
        var ai = new DeepSeekInterview(json, text ->
                "{\"action\":\"DONE\",\"chief\":\"鼻塞\",\"duration\":null,\"symptoms\":[\"头痛\"]}");
        assertTrue(ai.next(input).reply().contains("多久"));
        assertTrue(new DeepSeekInterview(json, text -> { throw new IllegalStateException(); })
                .next(input).reply().contains("多久"));
        assertTrue(new DeepSeekInterview(json, "deepseek", "", "deepseek-flash")
                .next(input).reply().contains("多久"));
    }
}
