package com.neuedu.cloudhospital.modules.triage.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.common.exception.ErrorCode;
import com.neuedu.cloudhospital.modules.triage.service.EncounterService;
import com.neuedu.cloudhospital.modules.triage.service.RegistrationService;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Framework errors stay 4xx, known business failures keep their status, unknown failures use 500/10000. */
class TriageEncounterErrorsTest {
    private RegistrationService registrationService;
    private EncounterService encounterService;
    private MockMvc registrationMvc;
    private MockMvc encounterMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        registrationService = mock(RegistrationService.class);
        encounterService = mock(EncounterService.class);
        registrationMvc = MockMvcBuilders.standaloneSetup(new RegistrationController(registrationService))
                .setControllerAdvice(new TriageEncounterErrors())
                .build();
        encounterMvc = MockMvcBuilders.standaloneSetup(new EncounterController(encounterService))
                .setControllerAdvice(new TriageEncounterErrors())
                .build();
    }

    @Test
    void unexpectedRegistrationFailureUsesSameTraceIdInResponseAndLog() throws Exception {
        when(registrationService.create(anyString(), any(), anyBoolean(), anyString()))
                .thenThrow(new IllegalStateException("boom"));

        Logger logger = (Logger) LoggerFactory.getLogger(TriageEncounterErrors.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            MvcResult result = registrationMvc.perform(post("/api/v1/triage/registrations")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("Idempotency-Key", "test-unexpected-error")
                            .content("{\"scheduleId\":\"401\",\"confirmed\":true}"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value(10000))
                    .andExpect(jsonPath("$.message").value("服务器内部错误"))
                    .andExpect(jsonPath("$.data").doesNotExist())
                    .andExpect(jsonPath("$.traceId").isNotEmpty())
                    .andReturn();

            String responseBody = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
            String traceId = objectMapper.readTree(responseBody).path("traceId").asText();
            assertThat(appender.list)
                    .anySatisfy(event -> assertThat(event.getFormattedMessage()).contains(traceId));
        }
        finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void unexpectedEncounterFailureUsesUnifiedInternalError() throws Exception {
        when(encounterService.getEncounter(1L)).thenThrow(new IllegalStateException("boom"));

        encounterMvc.perform(get("/api/v1/encounters/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(10000))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void explicitNullSessionIdIsBadRequest() throws Exception {
        registrationMvc.perform(post("/api/v1/triage/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "test-invalid-session")
                        .content("{\"sessionId\":null,\"scheduleId\":\"401\",\"confirmed\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void malformedJsonIsBadRequest() throws Exception {
        registrationMvc.perform(post("/api/v1/triage/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "test-malformed-json")
                        .content("{\"scheduleId\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    void missingStartIdempotencyHeaderIsBadRequest() throws Exception {
        encounterMvc.perform(post("/api/v1/encounters/1/start"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    void invalidVisitDateIsBadRequest() throws Exception {
        encounterMvc.perform(get("/api/v1/encounters").param("visitDate", "2027-01-05x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    void unsupportedMediaTypeIsClientErrorNotInternalError() throws Exception {
        registrationMvc.perform(post("/api/v1/triage/registrations")
                        .contentType(MediaType.TEXT_PLAIN)
                        .header("Idempotency-Key", "test-unsupported-media")
                        .content("{\"scheduleId\":\"401\",\"confirmed\":true}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    void unsupportedHttpMethodIsClientErrorNotInternalError() throws Exception {
        encounterMvc.perform(put("/api/v1/encounters/1/start"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void registrationConflictKeeps409And10009() throws Exception {
        when(registrationService.create(anyString(), any(), anyBoolean(), anyString()))
                .thenThrow(new RegistrationService.Failure(409, 10009, "重复提交"));

        registrationMvc.perform(post("/api/v1/triage/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "test-registration-conflict")
                        .content("{\"scheduleId\":\"401\",\"confirmed\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(10009));
    }

    @Test
    void quotaUnprocessableKeeps422And10022() throws Exception {
        when(registrationService.create(anyString(), any(), anyBoolean(), anyString()))
                .thenThrow(BizException.unprocessable("该时段已截止挂号"));

        registrationMvc.perform(post("/api/v1/triage/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "test-quota-422")
                        .content("{\"scheduleId\":\"401\",\"confirmed\":true}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value(10022));
    }

    @Test
    void encounterForbiddenKeeps403And20003() throws Exception {
        when(encounterService.getEncounter(1L))
                .thenThrow(new EncounterService.Failure(403, 20003, "无权查看"));

        encounterMvc.perform(get("/api/v1/encounters/1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(20003));
    }

    @Test
    void encounterConflictKeeps409And10009() throws Exception {
        when(encounterService.start(1L, "test-start-conflict"))
                .thenThrow(new EncounterService.Failure(409, 10009, "状态冲突"));

        encounterMvc.perform(post("/api/v1/encounters/1/start")
                        .header("Idempotency-Key", "test-start-conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(10009));
    }
}
