package com.neuedu.cloudhospital.modules.triage;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LocalInterviewTest {
    private final HttpClient client = HttpClient.newHttpClient();
    private String root;

    private JsonNode request(int status, String path, String body, String token) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create(root + path)).timeout(Duration.ofSeconds(5));
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (body != null) builder.header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        var result = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(status, result.statusCode(), result.body());
        return new ObjectMapper().readTree(result.body()).path("data");
    }

    @Test
    void httpConversation() throws Exception {
        try (var app = LocalInterview.start(0)) {
            root = "http://127.0.0.1:" + app.getWebServer().getPort() + "/api/v1/triage/sessions";
            request(401, "", "", null);
            String token = "demo-101";
            String path = "/" + request(200, "", "", token).get("sessionId").asText();
            String messages = path + "/messages";
            request(200, messages, "{\"content\":\"我咳嗽三天了\"}", token);
            request(422, path + "/summary", null, token);
            request(200, messages, "{\"content\":\"鼻塞\"}", token);
            assertEquals(4, request(200, messages, null, token).get("total").asInt());
            assertEquals("三天", request(200, path + "/summary", null, token).get("duration").asText());
            request(403, messages, null, "demo-102");
        }
    }
}
