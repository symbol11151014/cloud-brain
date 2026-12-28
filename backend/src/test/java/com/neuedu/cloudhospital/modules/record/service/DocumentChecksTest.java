package com.neuedu.cloudhospital.modules.record.service;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.shared.dto.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class DocumentChecksTest {
    @Test void unfinishedTemplateBlocksEachAffectedField() {
        var c=new ClinicalInfoDTO(1L,"复诊","时间：【待填写】",null,null,null);
        var issues=Workspace.documentChecks(new RecordResult(null,c,List.of(),List.of(),"评估：【待填写】"));
        assertThat(issues).extracting(Issue::field).containsExactly("presentIllness","assessment");
        assertThat(issues).allMatch(i->i.level().equals("BLOCK"));
    }
    @Test void repeatedVitalNamesRequireOneReview() {
        var signs=List.of(new VitalSignDTO("HR","70","bpm"),new VitalSignDTO(" hr ","71","bpm"));
        var c=new ClinicalInfoDTO(1L,"主诉","经过",null,null,signs);
        var issues=Workspace.documentChecks(new RecordResult(null,c,List.of(),List.of(),"医生意见"));
        assertThat(issues).hasSize(1);
        assertThat(issues.get(0).level()).isEqualTo("RISK");
    }
    @Test void completeDocumentNeedsNoAdditionalFlags() {
        var c=new ClinicalInfoDTO(1L,"主诉","经过",null,null,List.of());
        assertThat(Workspace.documentChecks(new RecordResult(null,c,List.of(),List.of(),"医生意见"))).isEmpty();
    }
}
