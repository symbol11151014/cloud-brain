package com.neuedu.cloudhospital.modules.triage.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Unknown failures use the scoped contract while local business handlers keep precedence. */
class TriageEncounterErrorsTest {
    private MockMvc registrationMvc;
    private MockMvc encounterMvc;

    @BeforeEach
    void setUp() {
        registrationMvc = MockMvcBuilders.standaloneSetup(new RegistrationController(null))
                .setControllerAdvice(new TriageEncounterErrors())
                .build();
        encounterMvc = MockMvcBuilders.standaloneSetup(new EncounterController(null))
                .setControllerAdvice(new TriageEncounterErrors())
                .build();
    }

    @Test
    void unexpectedRegistrationFailureUsesUnifiedInternalError() throws Exception {
        registrationMvc.perform(post("/api/v1/triage/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "test-unexpected-error")
                        .content("{\"scheduleId\":\"401\",\"confirmed\":true}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(10000))
                .andExpect(jsonPath("$.message").value("服务器内部错误"))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void unexpectedEncounterFailureUsesUnifiedInternalError() throws Exception {
        encounterMvc.perform(get("/api/v1/encounters/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(10000))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void controllerSpecificValidationHandlerStillTakesPrecedence() throws Exception {
        registrationMvc.perform(post("/api/v1/triage/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "test-invalid-session")
                        .content("{\"sessionId\":null,\"scheduleId\":\"401\",\"confirmed\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }
}
