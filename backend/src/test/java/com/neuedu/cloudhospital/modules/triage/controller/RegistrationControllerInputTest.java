package com.neuedu.cloudhospital.modules.triage.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/** Direct registration omits the optional triage session id. */
class RegistrationControllerInputTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void omittedSessionIdIsAcceptedForDirectRegistration() throws Exception {
        RegistrationController.Input input = objectMapper.readValue(
                "{\"scheduleId\":\"401\",\"confirmed\":true}", RegistrationController.Input.class);

        assertThat(input.sessionId()).isNull();
        assertThat(input.scheduleId()).isEqualTo("401");
        assertThat(input.confirmed()).isTrue();
    }

    @Test
    void explicitNullSessionIdIsAcceptedForDirectRegistration() throws Exception {
        RegistrationController.Input input = objectMapper.readValue(
                "{\"sessionId\":null,\"scheduleId\":\"401\",\"confirmed\":true}",
                RegistrationController.Input.class);

        assertThat(input.sessionId()).isNull();
    }
}
