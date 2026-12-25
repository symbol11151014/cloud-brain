package com.neuedu.cloudhospital.modules.triage.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

/** Direct registration omits the optional triage session id. */
class RegistrationControllerInputTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void omittedSessionIdIsAcceptedForDirectRegistration() throws Exception {
        RegistrationController.Input input = objectMapper.readValue(
                "{\"scheduleId\":\"401\",\"confirmed\":true}", RegistrationController.Input.class);

        assertThat(input.sessionId()).isNull();
        assertThat(input.scheduleId()).isEqualTo("401");
        assertThat(input.confirmed()).isTrue();
        assertThat(validator.validate(input)).isEmpty();
    }

    @Test
    void explicitNullSessionIdIsRejected() throws Exception {
        RegistrationController.Input input = objectMapper.readValue(
                "{\"sessionId\":null,\"scheduleId\":\"401\",\"confirmed\":true}",
                RegistrationController.Input.class);

        assertThat(input.sessionId()).isNull();
        assertThat(validator.validate(input)).isNotEmpty();
    }

    @Test
    void emptySessionIdIsRejected() throws Exception {
        RegistrationController.Input input = objectMapper.readValue(
                "{\"sessionId\":\"\",\"scheduleId\":\"401\",\"confirmed\":true}",
                RegistrationController.Input.class);

        assertThat(validator.validate(input)).isNotEmpty();
    }

    @Test
    void validSessionIdIsAcceptedForTriageRegistration() throws Exception {
        RegistrationController.Input input = objectMapper.readValue(
                "{\"sessionId\":\"701\",\"scheduleId\":\"401\",\"confirmed\":true}",
                RegistrationController.Input.class);

        assertThat(validator.validate(input)).isEmpty();
    }
}
