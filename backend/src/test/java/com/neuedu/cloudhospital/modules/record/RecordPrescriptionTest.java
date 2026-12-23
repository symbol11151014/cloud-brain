package com.neuedu.cloudhospital.modules.record;

import com.fasterxml.jackson.databind.*;
import com.neuedu.cloudhospital.shared.api.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** 独立联调库，导入两组建表脚本及虚构的 002 数据。两组的查询服务均使用真实实现。 */
@SpringBootTest(properties="hospital.ai.mode=mock")
@ActiveProfiles("mysql")
@AutoConfigureMockMvc(addFilters=false)
@Transactional
@EnabledIfEnvironmentVariable(named="T43_JOINT",matches="true")
@EnabledIfEnvironmentVariable(named="DB_URL",matches="jdbc:mysql://127[.]0[.]0[.]1:[0-9]+/t43_joint_test([?].*)?")
class RecordPrescriptionTest {
    @TestConfiguration
    static class Partners {
        // 三组独立分支没有二组的适配器类型。仅在联合测试时为一组尚未实现的回执服务透传写入。
        @Bean static BeanFactoryPostProcessor receiptFixture() {
            return factory -> {
                var port=org.springframework.util.ClassUtils.resolveClassName(
                    "com.neuedu.cloudhospital.modules.prescription.service.ReceiptPort",factory.getBeanClassLoader());
                if (factory.getBeanNamesForType(port).length==0)
                    factory.registerSingleton("testReceipts",mock(port,call -> switch(call.getMethod().getName()) {
                        case "replay" -> Optional.empty();
                        case "once" -> call.<Supplier<?>>getArgument(5).get();
                        default -> RETURNS_DEFAULTS.answer(call);
                    }));
            };
        }
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MedicalRecordQueryApi records;
    @Autowired PrescriptionQueryApi prescriptions;
    @Autowired DiagnosisQueryApi diagnoses;
    @Autowired HealthProfileQueryApi profiles;
    @MockitoBean EncounterApi visits;
    @MockitoBean PatientQueryApi patients;
    @MockitoBean TriageQueryApi triage;
    @MockitoBean ChatModel model;

    static final String RX="/api/v1/prescriptions", EMR="/api/v1/records";
    final Map<String,String> clinical=Map.of("encounterId","601","chiefComplaint","模拟主诉","presentIllness","模拟现病史");
    final Map<String,Object> diagnosis=Map.of("encounterId","601","diagnosisCode","DEMO01","diagnosisName","模拟诊断","confirmed",true);

    @BeforeEach void setup() {
        var doctor=new CurrentUserDTO(11L,Role.DOCTOR,null,201L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(doctor,null,List.of()));
        var e=new EncounterDTO(601L,101L,201L,301L,501L,EncounterStatus.IN_PROGRESS);
        when(visits.getEncounter(601L)).thenReturn(e);
        when(visits.withWriteLock(eq(601L),any())).thenAnswer(i->i.<Function<EncounterDTO,Object>>getArgument(1).apply(e));
        when(patients.getPatient(101L)).thenReturn(new PatientDTO(101L,"Demo","虚构患者",Gender.UNKNOWN,null));
        when(triage.findSummary(601L)).thenReturn(Optional.empty());
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    JsonNode call(MockHttpServletRequestBuilder request,Object body,int expected) throws Exception {
        if(body!=null) request.contentType("application/json").content(json.writeValueAsBytes(body));
        var response=mvc.perform(request.header("Idempotency-Key",UUID.randomUUID().toString())).andReturn().getResponse();
        var result=json.readTree(response.getContentAsByteArray());
        assertThat(response.getStatus()).as(result.toString()).isEqualTo(expected);
        if(expected==200) assertThat(result.path("code").asInt(-1)).isZero();
        return result;
    }
    JsonNode ok(MockHttpServletRequestBuilder request,Object body) throws Exception {
        return call(request,body,200).get("data");
    }
    String draft(String dx,List<String> ids) throws Exception {
        var flow=ok(post(EMR+"/workflows"),Map.of("encounterId","601","ruleCode","STANDARD")).get("workflowId").asText();
        assertThat(ok(post(EMR+"/workflows/"+flow+"/execute"),null).get("status").asText()).isEqualTo("SUCCEEDED");
        var note=ok(post(EMR+"/clinical-notes"),Map.of("workflowId",flow,"clinicalInfo",clinical,"prescriptionIds",ids));
        var result=ok(post(EMR+"/drafts"),Map.of("encounterId","601","clinicalInfo",clinical,"prescriptionIds",ids,
            "diagnosisIds",List.of(dx),"noteId",note.get("noteId")));
        return EMR+"/"+result.at("/summary/recordId").asText();
    }
    String createRx(String dx) throws Exception {
        var drug=ok(get(RX+"/drugs?keyword=DEMO-A"),null).at("/0/drugId");
        assertThat(drug.isTextual()).isTrue();
        var rx=ok(post(RX+"/manual-drafts"),Map.of("encounterId","601","diagnosisId",dx,"drugIds",List.of(drug)));
        assertThat(prescriptions.hasDrafts(601L)).isTrue();
        return rx.get("prescriptionId").asText();
    }
    void confirm(String id) throws Exception {
        String path=RX+"/"+id;
        var item=(com.fasterxml.jackson.databind.node.ObjectNode)ok(get(path),null).at("/items/0");
        item.put("dosage","模拟量").put("frequency","模拟频次").put("duration","模拟疗程").put("route","模拟途径");
        ok(put(path),Map.of("version",1,"items",List.of(item)));
        when(model.call(anyString())).thenReturn("[{\"decision\":\"PASS\",\"findings\":[]}]");
        assertThat(ok(post(path+"/ai-review"),Map.of("version",2,"clinical",clinical)).get("decision").asText()).isEqualTo("PASS");
        var tool=new AssistantMessage.ToolCall("demo","function","savePrescription","{\"prescriptionId\":"+id+",\"version\":2}");
        when(model.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(new Generation(
            new AssistantMessage("",Map.of(),List.of(tool))))));
        ok(post(path+"/confirm"),Map.of("version",2,"confirmed",true));
        assertThat(prescriptions.hasDrafts(601L)).isFalse();
        var page=ok(get(RX+"?encounterId=601&status=CONFIRMED&pageNum=1&pageSize=100"),null);
        assertThat(page.at("/records/0/prescriptionId").asText()).isEqualTo(id);
        assertThat(page.at("/records/0/items/0/quantity").isTextual()).isTrue();
    }

    @Test void confirmedPrescriptionAndArchiveRoundTrip() throws Exception {
        assertThat(ok(get(EMR+"/health-profiles/101"),null)).isEqualTo(json.valueToTree(profiles.getHealthProfile(101L)));
        var dx=ok(post(RX+"/diagnoses"),diagnosis).get("diagnosisId").asText();
        var page=ok(get(RX+"/diagnoses?encounterId=601&pageNum=1&pageSize=100"),null);
        assertThat(page.at("/records/0/diagnosisId").asText()).isEqualTo(dx);
        var id=createRx(dx);
        confirm(id);
        String path=draft(dx,List.of(id));
        var saved=ok(post(path+"/archive"),Map.of("version",1,"confirmed",true));
        assertThat(records.isArchived(601L)).isTrue();
        assertThat(records.listArchived(101L)).hasSize(1);
        var rows=ok(get(EMR+"?patientId=101&status=ARCHIVED&pageNum=1&pageSize=10"),null);
        assertThat(rows.at("/records/0")).isEqualTo(saved.get("summary"));
        var detail=ok(get(path),null);
        assertThat(detail.at("/clinicalInfo/encounterId").asText()).isEqualTo("601");
        assertThat(detail.get("prescriptions")).isEqualTo(json.valueToTree(prescriptions.listConfirmedPrescriptions(601L)));
        assertThat(detail.get("diagnoses")).isEqualTo(json.valueToTree(diagnoses.listConfirmedDiagnoses(601L)));
        call(post(RX+"/diagnoses"),diagnosis,409);
    }

    @Test void unfinishedThenChangedPrescriptionRequiresNewReview() throws Exception {
        var dx=ok(post(RX+"/diagnoses"),diagnosis).get("diagnosisId").asText();
        String path=draft(dx,List.of());
        var id=createRx(dx);
        var archive=Map.of("version",1,"confirmed",true);
        assertThat(call(post(path+"/archive"),archive,409).path("message").asText()).contains("草稿");
        confirm(id);
        assertThat(call(post(path+"/archive"),archive,409).path("message").asText()).contains("处方已变化");
        assertThat(records.isArchived(601L)).isFalse();
        ok(put(path),Map.of("clinicalInfo",clinical,"prescriptionIds",List.of(id),"assessment","已核对模拟处方","version",1));
        ok(post(path+"/archive"),Map.of("version",2,"confirmed",true));
        assertThat(records.isArchived(601L)).isTrue();
    }

    @Test void addedDiagnosisWithoutPrescriptionMustBeReviewedAgain() throws Exception {
        var dx=ok(post(RX+"/diagnoses"),diagnosis).get("diagnosisId").asText();
        String path=draft(dx,List.of());
        ok(post(RX+"/diagnoses"),Map.of("encounterId","601","diagnosisCode","DEMO02",
                "diagnosisName","补充模拟诊断","confirmed",true));
        var quality=ok(post(path+"/quality?version=1"),null);
        assertThat(quality.get("findings").toString()).contains("确认诊断已变化");
        var blocked=call(post(path+"/archive"),Map.of("version",1,"confirmed",true),409);
        assertThat(blocked.path("code").asInt()).isEqualTo(10009);
        var updated=ok(put(path),Map.of("clinicalInfo",clinical,"prescriptionIds",List.of(),
                "assessment","核对两项模拟诊断","version",1));
        assertThat(updated.get("diagnoses").size()).isEqualTo(2);
        var archived=ok(post(path+"/archive"),Map.of("version",2,"confirmed",true));
        assertThat(archived.get("prescriptions").size()).isZero();
        assertThat(archived.get("diagnoses")).isEqualTo(updated.get("diagnoses"));
    }

    @Test void unknownProfileIsNotTreatedAsEmptyByPrescriptionReview() throws Exception {
        var e=new EncounterDTO(601L,102L,201L,301L,501L,EncounterStatus.IN_PROGRESS);
        when(visits.getEncounter(601L)).thenReturn(e);
        when(visits.withWriteLock(eq(601L),any())).thenAnswer(i->i.<Function<EncounterDTO,Object>>getArgument(1).apply(e));
        when(patients.getPatient(102L)).thenReturn(new PatientDTO(102L,"Demo2","虚构患者乙",Gender.UNKNOWN,null));
        assertThat(profiles.getHealthProfile(102L).allergies()).isNull();
        var dx=ok(post(RX+"/diagnoses"),diagnosis).get("diagnosisId").asText();
        var id=createRx(dx);
        var review=ok(post(RX+"/"+id+"/ai-review"),Map.of("version",1,"clinical",clinical));
        assertThat(review.get("decision").asText()).isEqualTo("UNKNOWN");
        verifyNoInteractions(model);
    }
}
