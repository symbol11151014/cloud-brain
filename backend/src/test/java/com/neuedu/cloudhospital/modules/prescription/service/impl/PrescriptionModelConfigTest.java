package com.neuedu.cloudhospital.modules.prescription.service.impl;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PrescriptionModelConfigTest {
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

    @Test void customEndpointDoesNotReceiveSharedKeyByAccident() {
        assertThrows(IllegalArgumentException.class, () ->
                new PrescriptionModelConfig("openai", "https://other.example.com", "", "model", "openai", "https://example.com", "shared-key", "model"));
    }
}
