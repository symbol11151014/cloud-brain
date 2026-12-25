package com.neuedu.cloudhospital.modules.triage;

import com.neuedu.cloudhospital.modules.triage.controller.EncounterSummaryController;
import com.neuedu.cloudhospital.modules.triage.mapper.InterviewStore;
import com.neuedu.cloudhospital.shared.api.TriageQueryApi;
import com.neuedu.cloudhospital.shared.dto.CurrentUserDTO;
import com.neuedu.cloudhospital.shared.dto.TriageSummaryDTO;
import com.neuedu.cloudhospital.shared.enums.Role;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:visitSummary;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:../database/triage/001_create_triage_session.sql," +
        "file:../database/triage/002_create_triage_message.sql,file:../database/triage/003_create_triage_summary.sql"
})
@ActiveProfiles("mysql")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EncounterSummaryTest {
    private static final String PATH = "/api/v1/triage/encounters/{id}/summary";
    @Autowired JdbcTemplate db;
    @Autowired InterviewStore store;
    @Autowired TriageQueryApi api;
    @Autowired EncounterSummaryController controller;
    private MockMvc mvc;

    @BeforeAll
    void setup() {
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
        db.execute("CREATE TABLE base_encounter(id BIGINT PRIMARY KEY, registration_id BIGINT, patient_id BIGINT, doctor_id BIGINT)");
        db.execute("CREATE TABLE triage_registration(id BIGINT PRIMARY KEY, session_id BIGINT, patient_id BIGINT)");
        long first = store.create(101);
        store.finish(first, new TriageSummaryDTO(null, "鼻塞", List.of("鼻塞"), "两天", null));
        long latest = store.create(101);
        store.finish(latest, new TriageSummaryDTO(null, "咳嗽", List.of("咳嗽"), "三天", null));
        db.update("INSERT INTO triage_registration VALUES (1,?,101),(2,NULL,101),(3,?,101),(4,?,101),(5,?,101)",
                first, latest, store.create(102), store.create(101));
        db.update("INSERT INTO base_encounter VALUES (11,1,101,201),(12,2,101,201),(13,3,101,202)," +
                "(14,4,101,201),(15,5,101,201)");
    }

    @BeforeEach
    void doctor() {
        var user = new CurrentUserDTO(1L, Role.DOCTOR, null, 201L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void usesOnlyLinkedVisit() throws Exception {
        mvc.perform(get(PATH, 11)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.encounterId").value("11"))
                .andExpect(jsonPath("$.data.chiefComplaint").value("鼻塞"));
    }

    @Test
    void emptyIsOnlyForExistingVisit() throws Exception {
        assertTrue(api.findSummary(12L).isEmpty());
        mvc.perform(get(PATH, 12)).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get(PATH, 15)).andExpect(status().isNoContent());
        mvc.perform(get(PATH, 99)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(10004));
        mvc.perform(get(PATH, "invalid")).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsUnrelatedDoctorAndInconsistentSession() throws Exception {
        mvc.perform(get(PATH, 13)).andExpect(status().isForbidden());
        mvc.perform(get(PATH, 14)).andExpect(status().isConflict());
        clear();
        mvc.perform(get(PATH, 11)).andExpect(status().isUnauthorized());
    }
}
