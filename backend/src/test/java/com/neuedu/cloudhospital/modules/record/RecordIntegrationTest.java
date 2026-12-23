package com.neuedu.cloudhospital.modules.record;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import java.util.*;
import static com.neuedu.cloudhospital.modules.record.service.RecordFailure.*;

import com.fasterxml.jackson.databind.*;
import com.neuedu.cloudhospital.modules.record.facade.RecordQueries;
import com.neuedu.cloudhospital.shared.api.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import java.util.function.Function;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"hospital.ai.mode=mock","spring.datasource.url=${DB_URL}",
        "spring.datasource.username=${DB_USERNAME}","spring.datasource.password=${DB_PASSWORD}"})
@ActiveProfiles("record-test")
@AutoConfigureMockMvc(addFilters=false)
@EnabledIfEnvironmentVariable(named="T43_TEST", matches="true")
@EnabledIfEnvironmentVariable(named="DB_URL", matches="jdbc:mysql://[^/]+/t43_test([?].*)?")
@Transactional
class RecordIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired RecordQueries queries;
    @MockitoBean EncounterApi encounters;
    @MockitoBean PatientQueryApi patients;
    @MockitoBean TriageQueryApi triage;
    @MockitoBean DiagnosisQueryApi diagnoses;
    @MockitoBean PrescriptionQueryApi prescriptions;

    private static final String ROOT="/api/v1/records";
    private static final String INFO="""
            {"encounterId":"601","chiefComplaint":"模拟主诉","presentIllness":"模拟现病史"}
            """;
    private static final String CONFIRM="{\"version\":1,\"confirmed\":true}";

    private void login(CurrentUserDTO user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user,null,List.of()));
    }

    @BeforeEach
    void setup() {
        login(new CurrentUserDTO(2L,Role.DOCTOR,null,201L));
        var e=new EncounterDTO(601L,101L,201L,301L,501L,EncounterStatus.IN_PROGRESS);
        when(encounters.getEncounter(601L)).thenReturn(e);
        when(encounters.withWriteLock(eq(601L),any())).thenAnswer(i ->
                i.<Function<EncounterDTO,Object>>getArgument(1).apply(e));
        when(patients.getPatient(101L)).thenReturn(new PatientDTO(101L,"MR01","虚构患者",Gender.UNKNOWN,null));
        when(triage.findSummary(601L)).thenReturn(Optional.empty());
        when(diagnoses.listConfirmedDiagnoses(601L)).thenReturn(List.of());
        when(prescriptions.listConfirmedPrescriptions(601L)).thenReturn(List.of());
    }

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    private JsonNode call(MockHttpServletRequestBuilder req, int expected) throws Exception {
        var body=mvc.perform(req.contentType("application/json")).andExpect(status().is(expected))
                .andReturn().getResponse().getContentAsByteArray();
        var response=json.readTree(body);
        assertThat(response.path("traceId").asText()).isNotBlank();
        if (expected!=200) assertThat(response.get("data").isNull()).isTrue();
        return response;
    }

    private MockHttpServletRequestBuilder send(String path,String body) {
        return post(ROOT+path).header("Idempotency-Key","test-"+path).content(body);
    }

    private String draft() throws Exception {
        var w=call(send("/workflows","{\"encounterId\":\"601\",\"intent\":\"复诊\"}"),200).get("data");
        String flow="/workflows/"+w.get("workflowId").asText();
        assertThat(w.get("steps").size()).isEqualTo(4);
        call(send(flow+"/execute",""),200);
        call(send(flow+"/execute",""),200);
        assertThat(call(get(ROOT+flow),200).at("/data/status").asText()).isEqualTo("SUCCEEDED");
        var note=call(send("/clinical-notes",json.writeValueAsString(Map.of("workflowId",w.get("workflowId"),
                "clinicalInfo",json.readTree(INFO),"prescriptionIds",List.of()))),200).get("data");
        var info=call(send("/extractions",json.writeValueAsString(Map.of("encounterId","601",
                "text",note.get("content")))),200).get("data");
        assertThat(info.get("chiefComplaint").asText()).isEqualTo("模拟主诉");
        String payload=json.writeValueAsString(Map.of("encounterId","601","noteId",note.get("noteId"),
                "clinicalInfo",info,"diagnosisIds",List.of(),"prescriptionIds",List.of()));
        var result=call(send("/drafts",payload),200).get("data");
        assertThat(call(send("/drafts",payload),200).get("data")).isEqualTo(result);
        assertThat(call(send("/drafts",payload.replace("模拟主诉","其他")),409).get("code").asInt()).isEqualTo(10009);
        return "/"+result.at("/summary/recordId").asText();
    }

    @Test
    void directVisitCanRetryCompletionWithoutRearchiving() throws Exception {
        var demo=new RecordDemoTest.Fixtures(encounters,diagnoses,prescriptions,queries);
        when(encounters.getEncounter(601L)).thenAnswer(i->demo.encounter(601L));
        String key="emr-complete-601";
        String path=draft();
        verify(triage,atLeastOnce()).findSummary(601L);
        assertThat(queries.isArchived(601L)).isFalse();
        assertThat(demo.complete(601L,key)).isInstanceOf(org.springframework.http.ResponseEntity.class);
        call(send(path+"/archive",CONFIRM),200);
        when(prescriptions.hasDrafts(601L)).thenReturn(true);
        var conflict=(org.springframework.http.ResponseEntity<?>)demo.complete(601L,key);
        assertThat(conflict.getStatusCode().value()).isEqualTo(409);
        assertThat(encounters.getEncounter(601L).status()).isEqualTo(EncounterStatus.IN_PROGRESS);
        assertThat(queries.isArchived(601L)).isTrue();
        when(prescriptions.hasDrafts(601L)).thenReturn(false);
        var result=demo.complete(601L,key);
        assertThat(result).isInstanceOf(com.neuedu.cloudhospital.common.result.ApiResponse.class);
        assertThat(demo.complete(601L,key)).isEqualTo(result);
        assertThat(encounters.getEncounter(601L).status()).isEqualTo(EncounterStatus.COMPLETED);
        assertThat(queries.listArchived(101L)).hasSize(1);
    }

    @Test
    void noPrescriptionArchiveAndPatientPermissions() throws Exception {
        assertThat(call(get(ROOT+"/health-profiles/101"),200).at("/data/allergies").isArray()).isTrue();
        String path=draft();
        String action=path+"/archive";
        when(prescriptions.hasDrafts(601L)).thenReturn(true);
        call(send(action,CONFIRM),409);
        assertThat(queries.isArchived(601L)).isFalse();
        when(prescriptions.hasDrafts(601L)).thenReturn(false);
        var first=call(send(action,CONFIRM),200).get("data");
        assertThat(first.at("/summary/status").asText()).isEqualTo("ARCHIVED");
        assertThat(call(send(action,CONFIRM),200).get("data")).isEqualTo(first);
        assertThat(queries.listArchived(101L)).hasSize(1);
        login(new CurrentUserDTO(3L,Role.PATIENT,101L,null));
        assertThat(call(get(ROOT+path),200).get("data")).isEqualTo(first);
        assertThat(call(get(ROOT).param("patientId","101"),200).at("/data/total").asInt()).isOne();
        call(get(ROOT+"/health-profiles/102"),403);
        call(send(action,CONFIRM),403);
        login(new CurrentUserDTO(4L,Role.PATIENT,102L,null));
        call(get(ROOT+path),403);
    }

    @Test
    void diagnosisChangeRequiresNewReview() throws Exception {
        String path=draft();
        when(diagnoses.listConfirmedDiagnoses(601L)).thenReturn(List.of(
                new DiagnosisDTO(801L,601L,"DEMO","新诊断",DiagnosisStatus.CONFIRMED)));
        call(send(path+"/archive",CONFIRM),409);
        String body=json.writeValueAsString(Map.of("clinicalInfo",json.readTree(INFO),"version",1,
                "assessment","保留医生手写意见","prescriptionIds",List.of()));
        var saved=call(put(ROOT+path).content(body),200);
        assertThat(saved.at("/data/diagnoses/0/diagnosisName").asText()).isEqualTo("新诊断");
        assertThat(saved.at("/data/assessment").asText()).isEqualTo("保留医生手写意见");
        call(put(ROOT+path).content(body),409);
        call(send(path+"/archive",CONFIRM),409);
        call(send(path+"/archive",CONFIRM.replace("1","2")),200);
        assertThat(queries.isArchived(601L)).isTrue();
    }

    @Test
    void changedPrescriptionCannotBeArchived() throws Exception {
        String path=draft();
        var item=new PrescriptionItemDTO(901L,"教学药品","演示量","测试频次","示例途径",
                "示例疗程",new java.math.BigDecimal("2.00"),"片");
        var rx=new PrescriptionDTO(1001L,601L,201L,801L,PrescriptionStatus.CONFIRMED,List.of(item),1,
                java.time.OffsetDateTime.parse("2026-01-02T09:00:00+08:00"));
        when(prescriptions.listConfirmedPrescriptions(601L)).thenReturn(List.of(rx));
        call(send(path+"/archive",CONFIRM),409);
        assertThat(queries.isArchived(601L)).isFalse();
        String edit=json.writeValueAsString(Map.of("clinicalInfo",json.readTree(INFO),"version",1,
                "assessment","医生已重新核对处方","prescriptionIds",List.of("1001")));
        call(put(ROOT+path).content(edit),200);
        var result=call(send(path+"/archive",CONFIRM.replace("1","2")),200);
        assertThat(result.at("/data/prescriptions/0/items/0/quantity").asText()).isEqualTo("2.00");
        call(put(ROOT+path).content(edit),409);
    }

    @Test
    void qualityAndComparisonRespectSavedVersions() throws Exception {
        String path=draft();
        var quality=call(post(ROOT+path+"/quality?version=1"),200).get("data");
        assertThat(quality.get("mock").asBoolean()).isTrue();
        assertThat(quality.get("findings").toString()).contains("体格检查","诊断");
        call(get(ROOT+path+"/pdf"),409);
        for(int i=1;i<=2;i++) {
            String body=json.writeValueAsString(Map.of("clinicalInfo",json.readTree(INFO),"version",i,
                    "assessment","医生修订"+i,"prescriptionIds",List.of()));
            call(put(ROOT+path).content(body),200);
        }
        call(post(ROOT+path+"/quality?version=1"),409);
        call(send(path+"/archive",CONFIRM.replace("1","3")),200);
        var history=call(get(ROOT+path+"/revisions"),200).get("data");
        assertThat(history.size()).isEqualTo(4);
        assertThat(history.at("/0/snapshot/assessment").asText()).contains("模拟主诉");
        assertThat(history.at("/1/snapshot/assessment").asText()).isEqualTo("医生修订1");
        assertThat(history.at("/2/snapshot/assessment").asText()).isEqualTo("医生修订2");
        assertThat(history.at("/3/snapshot/summary/status").asText()).isEqualTo("ARCHIVED");
        login(new CurrentUserDTO(3L,Role.PATIENT,101L,null));
        call(get(ROOT+path+"/revisions"),403);
        call(post(ROOT+path+"/quality?version=4"),403);
    }

    @Test
    void digestOnlyIncludesOtherAuthorizedArchivedVisits() throws Exception {
        var next=new EncounterDTO(602L,101L,201L,301L,502L,EncounterStatus.IN_PROGRESS);
        when(encounters.getEncounter(602L)).thenReturn(next);
        String path=draft();
        String endpoint=ROOT+"/encounters/602/history-digest";
        assertThat(call(post(endpoint),200).at("/data/sources").size()).isZero();
        call(send(path+"/archive",CONFIRM),200);
        var digest=call(post(endpoint),200).get("data");
        assertThat(digest.at("/sources/0/encounterId").asText()).isEqualTo("601");
        assertThat(digest.get("summary").asText()).contains("模拟现病史");
        assertThat(call(post(ROOT+"/encounters/601/history-digest"),200).at("/data/sources").size()).isZero();
        login(new CurrentUserDTO(3L,Role.PATIENT,101L,null));
        call(post(endpoint),403);
    }

    @Test
    void ownerCanDownloadPaginatedArchiveOnly() throws Exception {
        String path=draft();
        String body=json.writeValueAsString(Map.of("clinicalInfo",json.readTree(INFO),"version",1,
                "assessment","演示记录，医生已核对本次诊疗情况。\n".repeat(44)+"测试记录结束","prescriptionIds",List.of()));
        call(put(ROOT+path).content(body),200);
        call(send(path+"/archive",CONFIRM.replace("1","2")),200);
        login(new CurrentUserDTO(3L,Role.PATIENT,101L,null));
        byte[] bytes=mvc.perform(get(ROOT+path+"/pdf")).andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Cache-Control","no-store")).andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1)).startsWith("%PDF-").contains("/Count 2 ");
        java.nio.file.Files.write(java.nio.file.Path.of("target","record-sample.pdf"),bytes);
        login(new CurrentUserDTO(4L,Role.PATIENT,102L,null));
        call(get(ROOT+path+"/pdf"),403);
    }

    @Test
    void rejectsMissingDataAndUntrustedIdentity() throws Exception {
        call(send("/workflows","{\"encounterId\":\"601\"}"),422);
        call(send("/extractions","{\"encounterId\":\"601\",\"text\":\"主诉：待补录\"}"),422);
        call(post(ROOT+"/workflows/1/execute"),400);
        login(new CurrentUserDTO(8L,Role.DOCTOR,null,888L));
        call(send("/workflows","{\"encounterId\":\"601\",\"ruleCode\":\"STANDARD\"}"),403);
        SecurityContextHolder.clearContext();
        call(get(ROOT+"/health-profiles/101"),401);
    }
}
