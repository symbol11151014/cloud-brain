package com.neuedu.cloudhospital.modules.prescription;

import java.util.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import com.neuedu.cloudhospital.modules.prescription.dto.Requests.*;
import com.neuedu.cloudhospital.modules.prescription.service.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named="RX_IT",matches="true")
class RxReviewDatabaseTest extends RxDatabaseFixture {
    @Test void localBlockCannotBeOverriddenByAiPassOrStaleAudit() throws Exception {
        var first=item("DEMO-A");
        var second=item("DEMO-B");
        var draft=workflow.draft(new Plan(601L,dx),List.of(first,second),"blocked-draft");
        var clinical=new ClinicalInfoDTO(601L,"模拟主诉","模拟病史",null,"模拟检查",null);
        when(model.call(anyString())).thenReturn("[{\"decision\":\"PASS\",\"findings\":[]}]");
        var result=assistant.aiReview(draft.prescriptionId(),1,clinical);
        assertEquals("BLOCK",result.decision());
        assertFalse(result.findings().isEmpty());
        verify(model).call(anyString());
        assertEquals("PASS",result.modelReview().decision());
        assertEquals("AI_BLOCK",db.latestAuditRisk(draft.prescriptionId(),1));
        var profile=profiles.getHealthProfile(101L);
        db.audit(draft.prescriptionId(),1,"AI_PASS",json.writeValueAsString(Map.of("profile",profile,"findings",List.of())));
        assertEquals(422,assertThrows(RxFailure.class,()->workflow.confirm(draft.prescriptionId(),new Confirm(1,true),"blocked-confirm")).status);
        assertEquals(PrescriptionStatus.DRAFT,queries.detail(draft.prescriptionId()).status());
    }

    @Test void aiApprovalIsBoundToPrescriptionVersionAndProfile() {
        db.cacheProduct("TEST-REVIEW","模拟审核药","模拟规格","片","模拟成分","教学来源");
        var drug=db.exact("TEST-REVIEW").get(0);
        var line=new PrescriptionItemDTO(drug.id(),drug.name(),"模拟用量","每日一次","口服","一天",BigDecimal.ONE,drug.unit());
        var draft=workflow.draft(new Plan(601L,dx),List.of(line),"review-draft");
        var clinical=new ClinicalInfoDTO(601L,"模拟主诉","模拟病史",null,"模拟检查",null);
        assertThrows(RxFailure.class,()->workflow.confirm(draft.prescriptionId(),new Confirm(1,true),"no-review"));
        when(model.call(anyString())).thenReturn("[{\"decision\":\"UNKNOWN\",\"findings\":[]}]");
        assertEquals("UNKNOWN",assistant.aiReview(draft.prescriptionId(),1,clinical).decision());
        assertThrows(RxFailure.class,()->workflow.confirm(draft.prescriptionId(),new Confirm(1,true),"unknown-review"));
        when(model.call(anyString())).thenReturn("[{\"decision\":\"PASS\",\"findings\":[{\"drugs\":[\"模拟审核药\"],\"reason\":\"存在冲突\"}]}]");
        assertEquals(502,assertThrows(RxFailure.class,()->assistant.aiReview(draft.prescriptionId(),1,clinical)).status);
        assertThrows(RxFailure.class,()->workflow.confirm(draft.prescriptionId(),new Confirm(1,true),"contradictory-review"));
        when(model.call(anyString())).thenReturn("[{\"decision\":\"PASS\",\"findings\":[]}]");
        assertEquals("PASS",assistant.aiReview(draft.prescriptionId(),1,clinical).decision());
        var changed=workflow.edit(draft.prescriptionId(),new Edit(1,List.of(line)));
        assertThrows(RxFailure.class,()->workflow.confirm(changed.prescriptionId(),new Confirm(2,true),"old-review"));
        assertEquals("PASS",assistant.aiReview(changed.prescriptionId(),2,clinical).decision());
        when(profiles.getHealthProfile(101L)).thenReturn(new HealthProfileDTO(101L,"病史变更",List.of(),List.of()));
        assertThrows(RxFailure.class,()->workflow.confirm(changed.prescriptionId(),new Confirm(2,true),"old-profile"));
        assertEquals("PASS",assistant.aiReview(changed.prescriptionId(),2,clinical).decision());
        assertEquals(PrescriptionStatus.CONFIRMED,workflow.confirm(changed.prescriptionId(),new Confirm(2,true),"approved").status());
    }

    @Test void aiFailureAndTimeoutReturnErrorsAndInvalidatePriorPass() throws Exception {
        var mvc=MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(json)).build();
        db.cacheProduct("TEST-AI-ERROR","模拟用药","模拟规格","片","模拟成分","教学来源");
        var drug=db.exact("TEST-AI-ERROR").get(0);
        var line=new PrescriptionItemDTO(drug.id(),drug.name(),"1 片","每日 1 次","口服","1 天",BigDecimal.ONE,drug.unit());
        var draft=workflow.draft(new Plan(601L,dx),List.of(line),"failure-draft");
        var clinical=new ClinicalInfoDTO(601L,"模拟主诉","模拟病史",null,"模拟检查",null);
        when(model.call(anyString())).thenReturn("[{\"decision\":\"PASS\",\"findings\":[]}]");
        assertEquals("PASS",assistant.aiReview(draft.prescriptionId(),1,clinical).decision());
        var body=Map.of("version",1,"clinical",Map.of("encounterId","601","chiefComplaint","模拟主诉","presentIllness","模拟病史"));
        reset(model);
        when(model.call(anyString())).thenThrow(new RuntimeException(new java.net.SocketTimeoutException("timeout")));
        var timeout=mvc.perform(post("/api/v1/prescriptions/"+draft.prescriptionId()+"/ai-review")
                .contentType("application/json").content(json.writeValueAsBytes(body))).andReturn().getResponse();
        assertEquals(504,timeout.getStatus());
        assertEquals(60004,json.readTree(timeout.getContentAsByteArray()).path("code").asInt());
        assertEquals("AI_ERROR",db.latestAuditRisk(draft.prescriptionId(),1));
        assertThrows(RxFailure.class,()->workflow.confirm(draft.prescriptionId(),new Confirm(1,true),"failed-check"));
        reset(model);
        when(model.call(anyString())).thenThrow(new RuntimeException("model unavailable"));
        var failure=mvc.perform(post("/api/v1/prescriptions/"+draft.prescriptionId()+"/ai-review")
                .contentType("application/json").content(json.writeValueAsBytes(body))).andReturn().getResponse();
        assertEquals(502,failure.getStatus());
        assertEquals(60002,json.readTree(failure.getContentAsByteArray()).path("code").asInt());
        assertEquals("AI_ERROR",db.latestAuditRisk(draft.prescriptionId(),1));
        assertEquals(502,assertThrows(RxFailure.class,()->assistant.suggest(clinical)).status);
        reset(model);
        when(model.call(anyString())).thenThrow(new RuntimeException(new java.net.http.HttpTimeoutException("timeout")));
        assertEquals(504,assertThrows(RxFailure.class,()->assistant.suggest(clinical)).status);
    }

    @Test @EnabledIfEnvironmentVariable(named="RX_REAL_AI",matches="true")
    void liveModelReviewsVirtualPrescription() {
        var api=org.springframework.ai.openai.api.OpenAiApi.builder()
                .baseUrl("https://api.deepseek.com").apiKey(System.getenv("DEEPSEEK_API_KEY")).build();
        var real=org.springframework.ai.openai.OpenAiChatModel.builder().openAiApi(api)
                .defaultOptions(org.springframework.ai.openai.OpenAiChatOptions.builder()
                        .model(System.getenv("DEEPSEEK_MODEL")).build()).build();
        var responseReceived=new java.util.concurrent.atomic.AtomicBoolean();
        when(model.call(anyString())).thenAnswer(call->{
            var response=real.call(call.<String>getArgument(0));
            responseReceived.set(true);
            return response;
        });
        db.cacheProduct("TEST-LIVE-REVIEW","虚构药物甲","虚构规格","片","虚构成分甲","教学来源");
        var drug=db.exact("TEST-LIVE-REVIEW").get(0);
        var line=new PrescriptionItemDTO(drug.id(),drug.name(),"模拟用量","每日一次","口服","一天",BigDecimal.ONE,drug.unit());
        var draft=workflow.draft(new Plan(601L,dx),List.of(line),"live-review");
        var clinical=new ClinicalInfoDTO(601L,"虚构主诉","虚构病史",null,"虚构检查",null);
        var result=assistant.aiReview(draft.prescriptionId(),1,clinical);
        assertTrue(responseReceived.get(),"未取得真实模型响应");
        assertTrue(List.of("PASS","WARNING","BLOCK","UNKNOWN").contains(result.decision()));
        assertEquals("AI_"+result.decision(),db.latestAuditRisk(draft.prescriptionId(),1));
    }

    @Test void keepsLocalBlockWhenModelFails() {
        var draft=workflow.draft(new Plan(601L,dx),List.of(item("DEMO-A"),item("DEMO-B")),"local-block");
        var clinical=new ClinicalInfoDTO(601L,"模拟主诉","模拟病史",null,null,null);
        when(model.call(anyString())).thenThrow(new RuntimeException("unavailable"));
        var checked=assistant.aiReview(draft.prescriptionId(),1,clinical);
        assertEquals("BLOCK",checked.decision());
        assertFalse(checked.findings().isEmpty());
        assertNull(checked.modelReview());
        assertEquals("AI_BLOCK",db.latestAuditRisk(draft.prescriptionId(),1));
        assertEquals(422,assertThrows(RxFailure.class,()->workflow.confirm(
                draft.prescriptionId(),new Confirm(1,true),"confirm-blocked")).status);
    }

    @Test void missingMedicationHistoryDoesNotCreateAnAiVerdict() {
        var draft=workflow.draft(new Plan(601L,dx),List.of(item("DEMO-A")),"incomplete-profile");
        var clinical=new ClinicalInfoDTO(601L,"模拟主诉","模拟病史",null,null,null);
        when(profiles.getHealthProfile(101L)).thenReturn(new HealthProfileDTO(101L,null,List.of(),null));
        var unknown=assistant.aiReview(draft.prescriptionId(),1,clinical);
        assertEquals("UNKNOWN",unknown.decision());
        assertNull(unknown.modelReview());
        when(profiles.getHealthProfile(101L)).thenReturn(new HealthProfileDTO(101L,null,List.of("模拟成分甲"),null));
        var blocked=assistant.aiReview(draft.prescriptionId(),1,clinical);
        assertEquals("BLOCK",blocked.decision());
        assertNull(blocked.modelReview());
        verify(model,never()).call(anyString());
        assertThrows(RxFailure.class,()->workflow.confirm(draft.prescriptionId(),new Confirm(1,true),"incomplete"));
    }

    @Test void preservesIndependentRiskSources() throws Exception {
        var drug=item("DEMO-A");
        when(profiles.getHealthProfile(101L)).thenReturn(new HealthProfileDTO(101L,null,List.of("模拟成分甲"),List.of()));
        var draft=workflow.draft(new Plan(601L,dx),List.of(drug),"allergy");
        var clinical=new ClinicalInfoDTO(601L,"模拟主诉","模拟病史",null,null,null);
        var finding=Map.of("drugs",List.of(drug.drugName()),"reason","独立复核发现过敏冲突");
        when(model.call(anyString())).thenReturn(json.writeValueAsString(
                List.of(Map.of("decision","BLOCK","findings",List.of(finding)))));
        var checked=assistant.aiReview(draft.prescriptionId(),1,clinical);
        assertEquals("BLOCK",checked.decision());
        assertEquals("命中过敏成分",checked.findings().get(0).reason());
        assertEquals("BLOCK",checked.modelReview().decision());
        assertEquals("独立复核发现过敏冲突",checked.modelReview().findings().get(0).reason());
        assertEquals("AI_BLOCK",db.latestAuditRisk(draft.prescriptionId(),1));
    }

    @Test void retriesContradictoryReasonWithoutGrantingApproval() {
        var draft=workflow.draft(new Plan(601L,dx),List.of(item("DEMO-A")),"inconsistent-review");
        var clinical=new ClinicalInfoDTO(601L,"模拟主诉","模拟病史",null,null,null);
        when(model.call(anyString())).thenReturn("""
                [{"decision":"BLOCK","findings":[{"drugs":["模拟药物甲"],"reason":"不构成明确的药物过敏冲突。"}]}]
                """);
        assertEquals(502,assertThrows(RxFailure.class,()->assistant.aiReview(draft.prescriptionId(),1,clinical)).status);
        verify(model,times(2)).call(anyString());
        assertEquals("AI_ERROR",db.latestAuditRisk(draft.prescriptionId(),1));
        assertThrows(RxFailure.class,()->workflow.confirm(draft.prescriptionId(),new Confirm(1,true),"bad-review"));
    }
}
