package com.neuedu.cloudhospital.modules.triage.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.shared.api.DoctorQueryApi;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.VisitSlot;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ScheduleAssistantTest {
    private final ObjectMapper json = new ObjectMapper();
    private final DoctorQueryApi directory = mock(DoctorQueryApi.class);
    private final LocalDate date = LocalDate.of(2026, 12, 26);

    String ask(String tool, Map<String, String> args) throws Exception {
        when(directory.listDepartments()).thenReturn(List.of(new DepartmentDTO(301L,"GP","全科门诊","常见病")));
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            var request = json.readTree(exchange.getRequestBody());
            var function = Map.of("name", tool, "arguments", json.writeValueAsString(args));
            var calls = List.of(Map.of("id", "call_1", "type", "function", "function", function));
            var message = Map.of("role", "assistant", "content", "虚构医生 999 个号", "tool_calls", calls);
            byte[] response = json.writeValueAsBytes(Map.of("id","local","model","deepseek-flash","created",1,
                    "choices", List.of(Map.of("index",0,"finish_reason","tool_calls","message",message))));
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(request.path("tools").size() == 2 && !request.has("response_format") ? 200 : 400,
                    response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            var model = DeepSeekInterview.buildModel(json, "fake", "deepseek-flash",
                    "http://127.0.0.1:" + server.getAddress().getPort());
            var clock = Clock.fixed(Instant.parse("2026-12-25T04:00:00Z"), ZoneId.of("Asia/Shanghai"));
            return new ScheduleAssistant(directory, model, clock).answer("明天全科门诊还有几个号？");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void dispatchesRealCallbackAndOnlyUsesDirectoryResults() throws Exception {
        when(directory.listSchedules(301L, date)).thenReturn(List.of(
                new ScheduleDTO(401L,201L,301L,date,VisitSlot.MORNING,2),
                new ScheduleDTO(402L,202L,301L,date,VisitSlot.AFTERNOON,0)));
        when(directory.getDoctor(201L)).thenReturn(new DoctorDTO(201L,"张医生",301L,"医师","全科"));
        String reply = ask("queryAvailableDoctors", Map.of("departmentId","301","visitDate",date.toString()));
        assertTrue(reply.contains("张医生") && reply.contains("余号 2"), reply);
        assertFalse(reply.contains("999"));
        verify(directory, never()).getDoctor(202L);
    }

    @Test
    void rejectsUnknownIdDateAndWriteTool() throws Exception {
        assertTrue(ask("listDepartments", Map.of()).contains("全科门诊"));
        assertFalse(ask("createRegistration", Map.of()).contains("999"));
        ask("queryAvailableDoctors", Map.of("departmentId","999","visitDate",date.toString()));
        ask("queryAvailableDoctors", Map.of("departmentId","301","visitDate","2020-01-01"));
        verify(directory, never()).listSchedules(any(), any());
    }

    @Test
    void separatesLookupFromSymptoms() {
        assertTrue(ScheduleAssistant.isLookup("明天有没有擅长呼吸道疾病的医生，还有几个号？"));
        assertFalse(ScheduleAssistant.isLookup("我咳嗽三天"));
        assertFalse(ScheduleAssistant.isLookup("紧急，转人工帮我预约"));
    }
}
