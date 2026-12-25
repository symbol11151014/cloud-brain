package com.neuedu.cloudhospital.modules.prescription.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.annotation.Tool;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class PrescriptionModelConfigTest {
    public static class SaveTool {
        @Tool(description="Save a confirmed prescription")
        public String savePrescription(long prescriptionId,int version) { return "ok"; }
    }
    @Test void emptyConfigurationUsesSharedClient() {
        var config = new PrescriptionModelConfig("", "", "", "", "mock", "", "", "");
        assertFalse(config.configured());
        assertNull(config.model());
    }

    @Test void independentMockDoesNotUseSharedModel() {
        var config = new PrescriptionModelConfig("mock", "", "", "", "openai", "https://example.com", "key", "model");
        assertTrue(config.configured());
        assertNull(config.model());
    }

    @Test void independentModelRequiresCredentials() {
        assertThrows(IllegalArgumentException.class, () ->
                new PrescriptionModelConfig("openai", "https://example.com", "", "model", "mock", "", "", ""));
    }

    @Test void independentModelCanUseSharedDefaults() {
        var config = new PrescriptionModelConfig("openai", "", "", "rx-model", "mock", "https://example.com", "key", "shared-model");
        assertNotNull(config.model());
    }

    @Test void sharedOpenAiConfigurationProvidesToolCapableModel() {
        var config = new PrescriptionModelConfig("", "", "", "", "openai", "https://example.com", "key", "shared-model");
        assertFalse(config.configured());
        assertNotNull(config.model());
    }

    @Test void sharedModelCanRequestSaveTool() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/v1/chat/completions", exchange -> {
            var response="""
                {"id":"test","object":"chat.completion","created":1,"model":"test","choices":[{"index":0,"finish_reason":"tool_calls","message":{"role":"assistant","content":null,"tool_calls":[{"id":"call1","type":"function","function":{"name":"savePrescription","arguments":"{\\\"prescriptionId\\\":1,\\\"version\\\":2}"}}]}}],"usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}
                """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(200,response.length);
            try (var out=exchange.getResponseBody()) { out.write(response); }
        });
        server.start();
        try {
            String url="http://127.0.0.1:"+server.getAddress().getPort();
            var config=new PrescriptionModelConfig("","","","","openai",url,"test-key","test-model");
            var options=ToolCallingChatOptions.builder().toolCallbacks(ToolCallbacks.from(new SaveTool()))
                    .internalToolExecutionEnabled(false).build();
            var calls=config.model().call(new Prompt("Request the save tool",options)).getResult().getOutput().getToolCalls();
            assertEquals(1,calls.size());
            assertEquals("savePrescription",calls.get(0).name());
            assertTrue(calls.get(0).arguments().contains("prescriptionId"));
        } finally { server.stop(0); }
    }

    @Test void customEndpointDoesNotReceiveSharedKeyByAccident() {
        assertThrows(IllegalArgumentException.class, () ->
                new PrescriptionModelConfig("openai", "https://other.example.com", "", "model", "openai", "https://example.com", "shared-key", "model"));
    }
}
