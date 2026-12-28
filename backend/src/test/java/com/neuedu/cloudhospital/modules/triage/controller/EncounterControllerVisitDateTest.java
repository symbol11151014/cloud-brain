package com.neuedu.cloudhospital.modules.triage.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.modules.triage.service.EncounterService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class EncounterControllerVisitDateTest {
    private EncounterService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(EncounterService.class);
        mvc = MockMvcBuilders.standaloneSetup(new EncounterController(service)).build();
    }

    @Test
    void passesIsoVisitDateToService() throws Exception {
        LocalDate visitDate = LocalDate.of(2027, 1, 5);
        when(service.list("WAITING", visitDate, 1, 20))
                .thenReturn(new PageResult<>(List.of(), 0, 1, 20));

        mvc.perform(get("/api/v1/encounters")
                        .param("status", "WAITING")
                        .param("visitDate", "2027-01-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        Mockito.verify(service).list("WAITING", visitDate, 1, 20);
    }

    @Test
    void rejectsMalformedVisitDate() throws Exception {
        mvc.perform(get("/api/v1/encounters").param("visitDate", "2027-01-05x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        verifyNoInteractions(service);
    }
}
