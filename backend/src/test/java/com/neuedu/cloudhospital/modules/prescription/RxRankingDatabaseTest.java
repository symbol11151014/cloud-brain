package com.neuedu.cloudhospital.modules.prescription;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import com.neuedu.cloudhospital.modules.prescription.dto.Requests.Diagnosis;
import com.neuedu.cloudhospital.modules.prescription.service.RxFailure;
import com.neuedu.cloudhospital.modules.prescription.service.impl.RxAssistant.*;
import com.neuedu.cloudhospital.shared.dto.ClinicalInfoDTO;
import com.neuedu.cloudhospital.shared.dto.HealthProfileDTO;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named="RX_IT",matches="true")
class RxRankingDatabaseTest extends RxDatabaseFixture {
    private CaseInput input(long id) {
        return new CaseInput(new ClinicalInfoDTO(601L,"模拟主诉","模拟病史",null,null,null),id,List.of());
    }

    private String answer(Ranking... items) throws Exception {
        return json.writeValueAsString(List.of(items));
    }

    @Test void retriesReferencesToInternalDrugNumbers() throws Exception {
        var id=item("DEMO-A").drugId();
        when(model.call(anyString())).thenReturn(answer(new Ranking(id,"不推荐与28或83同用")),
                answer(new Ranking(id,"模拟依据")));
        var results=assistant.rank(input(dx));
        verify(model,times(2)).call(anyString());
        assertEquals("模拟依据",results.get(0).reason());
    }

    @Test void rejectsKnownInteractionEvenIfBothDrugsAreEligibleSeparately() throws Exception {
        var a=new Ranking(item("DEMO-A").drugId(),"模拟依据甲");
        var b=new Ranking(item("DEMO-B").drugId(),"模拟依据乙");
        when(model.call(anyString())).thenReturn(answer(a,b));
        assertEquals(502,assertThrows(RxFailure.class,()->assistant.rank(input(dx))).status);
        verify(model,times(2)).call(anyString());
    }

    private long candidate(String code,String ingredient,String diagnosis) {
        db.cacheProduct(code,ingredient+"·教学片","模拟规格","片",ingredient,"教学来源");
        long id=db.exact(code).get(0).id();
        jdbc.update("insert into rx_indication(diagnosis_code,drug_id,allowed,reason) values(?,?,true,?)",
                diagnosis,id,"虚构关联记录");
        return id;
    }

    @Test void rejectsRepeatedAlternativeDrugs() throws Exception {
        var first=candidate("TEST-RANK-A","西替利嗪","DEMO01");
        var second=candidate("TEST-RANK-B","氯雷他定","DEMO01");
        when(model.call(anyString())).thenReturn(answer(new Ranking(first,"候选甲"),new Ranking(second,"候选乙")));
        assertEquals(502,assertThrows(RxFailure.class,()->assistant.rank(input(dx))).status);
        verify(model,times(2)).call(anyString());
    }

    @Test void catalogRecognizesVerifiedDiagnosisAndSeparatesAllergyEvidence() throws Exception {
        var diagnosis=workflow.diagnose(new Diagnosis(601L,"J30.4","过敏性鼻炎",true),"rhinitis");
        long first=candidate("TW-TEST-CET","西替利嗪","J30.4");
        long second=candidate("TW-TEST-LEV","左西替利嗪","J30.4");
        long other=candidate("TW-TEST-LOR","氯雷他定","J30.4");
        when(profiles.getHealthProfile(101L)).thenReturn(new HealthProfileDTO(101L,null,List.of("西替利嗪"),List.of()));
        when(model.call(anyString())).thenReturn(answer(new Ranking(other,"模拟依据")));
        var result=assistant.rankWithEvidence(input(diagnosis.diagnosisId()));
        assertEquals(List.of(other),result.recommendations().stream().map(r->r.drug().drugId()).toList());
        var excluded=result.excluded().stream().map(r->r.drug().drugId()).toList();
        assertTrue(excluded.containsAll(List.of(first,second)));
        assertTrue(result.excluded().stream().filter(r->r.drug().drugId()==second)
                .flatMap(r->r.paths().stream()).anyMatch(path->path.source().startsWith("DailyMed 4.1")));
    }
}
