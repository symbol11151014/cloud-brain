package com.neuedu.cloudhospital.modules.prescription;

import com.neuedu.cloudhospital.modules.prescription.dto.Requests.Check;
import com.neuedu.cloudhospital.modules.prescription.dto.Requests.Confirm;
import com.neuedu.cloudhospital.modules.prescription.dto.Requests.Diagnosis;
import com.neuedu.cloudhospital.modules.prescription.service.impl.RxAssistant.CaseInput;
import com.neuedu.cloudhospital.modules.record.service.RecordAccess;
import com.neuedu.cloudhospital.shared.dto.ClinicalInfoDTO;
import com.neuedu.cloudhospital.shared.dto.HealthProfileDTO;
import com.neuedu.cloudhospital.shared.enums.PrescriptionStatus;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/** Real model smoke tests for virtual joint-integration cases in an isolated training database. */
@EnabledIfEnvironmentVariable(named = "RX_JOINT_LIVE", matches = "true")
class RxJointCaseLiveTest extends RxDatabaseFixture {
    @Autowired RecordAccess recordAccess;

    private record Demo(String label, String chief, String illness, String examination,
                        Map<String, String> diagnoses, String drugCode) {}

    @RepeatedTest(6)
    void upperRespiratoryInfection(RepetitionInfo run) {
        exercise(new Demo("URI", "咳嗽、流涕、咽痛、低热3天",
                "3天前开始清水样流涕，伴咽痛和偶尔干咳。最高体温37.8℃，以咽痛最困扰。"
                + "可正常饮水进食，无气促、胸痛、咯血。",
                "体温37.7℃，咽部轻度充血，无扁桃体脓性渗出，双肺呼吸音清，血氧饱和度98%。",
                Map.of("J00", "急性鼻咽炎", "J06.9", "急性上呼吸道感染"),
                "TW-DHY05106239400"), run);
    }

    @RepeatedTest(6)
    void acuteGastroenteritis(RepetitionInfo run) {
        exercise(new Demo("GI", "腹痛、腹泻、恶心2天",
                "2天前进食存放过久的熟食后出现阵发性轻度腹部绞痛、水样便和恶心。"
                + "过去24小时约5次水样便，无血便、黑便或发热，无持续呕吐。能少量反复饮水，自觉口渴。",
                "体温36.7℃，脉搏82次/分，血压118/76 mmHg。神志清晰，口唇稍干，腹软，"
                + "无局限性压痛及反跳痛，尿量较平日略减。",
                Map.of("A09", "急性胃肠炎", "A09.0", "感染性胃肠炎", "A09.9", "未特指病因的胃肠炎"),
                "EDU-ORS-DIORALYTE"), run);
    }

    private void exercise(Demo demo, RepetitionInfo run) {
        String tag = "RX_CASE " + demo.label() + " " + run.getCurrentRepetition();
        when(profiles.getHealthProfile(101L)).thenReturn(new HealthProfileDTO(
                101L, "成年，无特殊既往病史，无已知药物过敏史，无当前用药。", List.of(), List.of()));
        var clinical = new ClinicalInfoDTO(601L, demo.chief(), demo.illness(), null, demo.examination(), List.of());
        var suggestions = assistant.suggest(clinical);
        var suggested = suggestions.stream().filter(row -> demo.diagnoses().containsKey(row.diagnosisCode()))
                .findFirst().orElseThrow(() -> new AssertionError(tag + " suggestions " + suggestions));
        System.out.println(tag + " DIAGNOSIS " + suggested.diagnosisCode());

        var diagnosis = workflow.diagnose(new Diagnosis(601, suggested.diagnosisCode(),
                demo.diagnoses().get(suggested.diagnosisCode()), true), UUID.randomUUID().toString());
        var ranked = assistant.rankWithEvidence(new CaseInput(clinical, diagnosis.diagnosisId(), List.of()));
        var candidate = ranked.recommendations().stream().filter(row -> row.drug().drugCode().equals(demo.drugCode()))
                .findFirst().orElseThrow(() -> new AssertionError(tag + " recommendations " + ranked));
        System.out.println(tag + " RECOMMENDED " + candidate.drug().drugCode());
        assertFalse(candidate.paths().isEmpty(), tag + " evidence");
        assertTrue(candidate.paths().stream().anyMatch(path -> path.nodes().contains(diagnosis.diagnosisCode())),
                tag + " indication evidence");
        assertTrue(ranked.excluded().isEmpty(), tag + " no known allergy");
        System.out.println(tag + " EVIDENCE");

        var draft = assistant.compose(new CaseInput(clinical, diagnosis.diagnosisId(), List.of(candidate.drug().drugId())),
                UUID.randomUUID().toString()).prescription();
        assertEquals(PrescriptionStatus.DRAFT, draft.status(), tag);
        assertEquals(List.of(candidate.drug().drugId()), draft.items().stream().map(item -> item.drugId()).toList(), tag);
        var item = draft.items().get(0);
        assertTrue(List.of(item.dosage(), item.route(), item.frequency(), item.duration()).stream()
                .noneMatch(value -> value.isBlank() || value.contains("待医生核定")), tag + " incomplete dose");
        assertTrue(item.quantity().signum() > 0, tag);
        System.out.println(tag + " DRAFT");
        assertTrue(recordAccess.medications(601L).isEmpty(), tag + " draft hidden from record module");

        var rules = workflow.check(new Check(601, diagnosis.diagnosisId(), draft.items()));
        assertEquals("PASS", rules.risk().name(), tag + " rules " + rules.findings());
        System.out.println(tag + " RULES_PASS");
        var audited = assistant.aiReview(draft.prescriptionId(), draft.version(), clinical);
        assertEquals("PASS", audited.decision(), tag + " review " + audited);
        assertNotNull(audited.modelReview(), tag);
        System.out.println(tag + " AI_PASS");

        var saved = assistant.save(draft.prescriptionId(), new Confirm(draft.version(), true), UUID.randomUUID().toString());
        assertEquals(PrescriptionStatus.CONFIRMED, saved.status(), tag);
        System.out.println(tag + " SAVED");
        assertTrue(recordAccess.confirmed(601L).contains(diagnosis), tag + " diagnosis query");
        assertEquals(List.of(saved), recordAccess.medications(601L), tag + " prescription query");
        System.out.println(tag + " HANDOFF");
    }
}
