package com.neuedu.cloudhospital.modules.prescription;

import java.util.*;
import com.fasterxml.jackson.databind.*;
import com.neuedu.cloudhospital.modules.prescription.controller.PrescriptionController;
import org.springframework.ai.chat.model.*;
import java.math.BigDecimal;
import java.util.function.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import com.neuedu.cloudhospital.modules.prescription.service.impl.RxAssistant;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import com.neuedu.cloudhospital.modules.prescription.dto.Requests.*;
import com.neuedu.cloudhospital.modules.prescription.facade.RxQueries;
import com.neuedu.cloudhospital.modules.prescription.mapper.RxMapper;
import com.neuedu.cloudhospital.modules.prescription.service.*;
import com.neuedu.cloudhospital.modules.prescription.service.impl.RxWorkflow;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.api.*;
import com.neuedu.cloudhospital.shared.enums.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties="rx.training-rules=../database/prescription/training/rules.txt")
@ActiveProfiles("mysql")
@Transactional
@Import(RxDatabaseFixture.Partners.class)
abstract class RxDatabaseFixture {
    @TestConfiguration
    static class Partners {
        @Bean @Primary ChatModel testChatModel() { return mock(ChatModel.class); }
        @Bean @Primary EncounterApi visits() { return mock(EncounterApi.class); }
        @Bean @Primary HealthProfileQueryApi profiles() { return mock(HealthProfileQueryApi.class); }
        @Bean @Primary MedicalRecordQueryApi records() { return mock(MedicalRecordQueryApi.class); }
        @Bean @Primary ReceiptPort receipts() {
            return spy(new ReceiptPort() {
                public <T> Optional<T> replay(long user,String op,String key,Object req,Class<T> type) {
                    return Optional.empty();
                }
                public <T> T once(long user,String op,String key,Object req,Class<T> type,Supplier<T> work) {
                    return work.get();
                }
            });
        }
    }
    @Autowired ObjectMapper json;
    @Autowired PrescriptionController controller;
    @Autowired ChatModel model;
    @Autowired RxAssistant assistant;
    @Autowired RxWorkflow workflow;
    @Autowired RxQueries queries;
    @Autowired RxMapper db;
    @Autowired EncounterApi visits;
    @Autowired HealthProfileQueryApi profiles;
    @Autowired MedicalRecordQueryApi records;
    @Autowired ReceiptPort receipts;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    long dx;
    PrescriptionItemDTO item(String code) {
        var drug=db.search(code).get(0);
        return new PrescriptionItemDTO(drug.id(),drug.name(),"模拟量","模拟频次","模拟途径","模拟疗程",BigDecimal.ONE,drug.unit());
    }
    void login(long doctor) {
        var principal=new CurrentUserDTO(11L,Role.DOCTOR,null,doctor);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(principal,null,List.of()));
    }
    @BeforeEach void setup() {
        reset(visits,profiles,records,model);
        login(201);
        var visit=new EncounterDTO(601L,101L,201L,301L,501L,EncounterStatus.IN_PROGRESS);
        when(visits.getEncounter(601L)).thenReturn(visit);
        when(visits.withWriteLock(eq(601L),any())).thenAnswer(call->
            call.<Function<EncounterDTO,Object>>getArgument(1).apply(visit));
        when(profiles.getHealthProfile(101L)).thenReturn(new HealthProfileDTO(101L,null,List.of(),List.of()));
        dx=workflow.diagnose(new Diagnosis(601L,"DEMO01","模拟诊断",true),"dx").diagnosisId();
    }
    @AfterEach void clear(){ SecurityContextHolder.clearContext(); }
}
