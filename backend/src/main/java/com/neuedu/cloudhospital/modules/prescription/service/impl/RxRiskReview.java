package com.neuedu.cloudhospital.modules.prescription.service.impl;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.modules.prescription.service.*;
import com.neuedu.cloudhospital.modules.prescription.service.impl.RxAssistant.*;
import static com.neuedu.cloudhospital.modules.prescription.service.RxFailure.require;
import com.neuedu.cloudhospital.modules.prescription.enums.DrugRisk;
import com.neuedu.cloudhospital.modules.prescription.mapper.RxMapper;
import com.neuedu.cloudhospital.modules.prescription.facade.RxQueries;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.PrescriptionStatus;

/** Keeps the model verdict separate from the effective decision used for confirmation. */
@Component
@Profile({"mysql","prod"})
class RxRiskReview {
    private final RxQueries queries;
    private final RxAccess access;
    private final RxMapper db;
    private final RxWorkflow workflow;
    private final SafetyReview review;
    private final ObjectMapper json;
    private final RxModelGateway gateway;

    RxRiskReview(RxQueries queries,RxAccess access,RxMapper db,RxWorkflow workflow,
                 SafetyReview review,ObjectMapper json,RxModelGateway gateway) {
        this.queries=queries;
        this.access=access;
        this.db=db;
        this.workflow=workflow;
        this.review=review;
        this.json=json;
        this.gateway=gateway;
    }

    ReviewOutcome check(long id,int version,ClinicalInfoDTO clinical) {
        var rx=queries.detail(id);
        require(rx!=null && rx.status()==PrescriptionStatus.DRAFT && rx.version()==version,409,"草稿已变化");
        require(clinical!=null&&clinical.encounterId().equals(rx.encounterId()),422,"病情资料与本次处方不匹配");
        // Invalidate an earlier approval as soon as a new check begins, including if a dependency fails.
        db.audit(id,version,"AI_PENDING","[]");
        var diagnosis=workflow.diagnosis(rx.encounterId(),rx.diagnosisId());
        var profile=access.profile(access.read(rx.encounterId()));
        var evidence=review.explain(diagnosis,profile,rx.items());
        var rules=evidence.result();
        boolean blocked=rules.risk()==DrugRisk.BLOCK;
        var local=evidence.paths().stream().filter(path->path.risk()==DrugRisk.BLOCK)
                .map(path->new AiFinding(rx.items().stream().map(PrescriptionItemDTO::drugName)
                        .filter(path.nodes()::contains).distinct().toList(),path.reason()))
                .distinct().toList();
        if(profile.allergies()==null || profile.currentMedications()==null ||
                java.util.stream.Stream.concat(profile.allergies().stream(),profile.currentMedications().stream())
                    .anyMatch(v->v==null || v.isBlank() || v.equalsIgnoreCase("unknown") || v.equals("未知"))) {
            var state=blocked?"BLOCK":"UNKNOWN";
            db.audit(id,version,"AI_"+state,json.valueToTree(Map.of("profile",profile,"findings",local)).toString());
            return new ReviewOutcome(state,local,null);
        }
        try {
            var drugFacts=rx.items().stream().map(item->{
                var drug=db.drug(item.drugId());
                if(drug==null)return Map.<String,Object>of("drugId",item.drugId(),"name",item.drugName(),"ingredients",List.of());
                return Map.<String,Object>of("drugId",drug.id(),"name",drug.name(),
                        "ingredient",Objects.toString(drug.ingredient(),""),"ingredients",db.ingredients(drug.id()));
            }).toList();
            var decisions=gateway.generate("""
                    仅处理虚构教学病例。结合已确认诊断、病史、过敏、当前用药和处方，分析药物相互作用和其他风险。只返回一个元素的 JSON 数组：
                    decision 为 PASS、WARNING、BLOCK 或 UNKNOWN，findings 为数组，每项只含 drugs 字符串数组和 reason 短句。
                    drugFacts 包含各处方药已知成分；结合患者过敏史、当前用药、已有证据与成分分析相互作用。
                    先核对事实再确定等级。findings 只写实际发现的风险，不列已排除的风险。逐一独立核对处方成分与过敏史，明确命中过敏成分时返回 BLOCK 并单独列出该药。
                    区分既往过敏药、现用药和本次处方。既往过敏药不代表正在服用。仅凭同一治疗类别不能认定交叉过敏。
                    核对具体成分、已知交叉反应或说明书禁忌，指出支持风险的具体关联。不能可靠判断时返回 UNKNOWN。
                    本地组合规则未收录不代表有风险；不得编造药物相互作用或把资料缺失当作没有风险。
                    结合已知药物知识和提供的资料，能判断未发现风险时返回 PASS 和空 findings；发现风险返回 WARNING，严重冲突返回 BLOCK，
                    并在 findings 写涉及的处方药名和原因。资料不足或无法可靠判断返回 UNKNOWN。drugs 必须原样使用处方药名。
                    不输出资料不足、请医生核定等泛化说明。
                    """,Map.of("clinical",clinical,"diagnosis",diagnosis,"history",profile,"items",rx.items(),
                    "drugFacts",drugFacts,"ruleResult",blocked?List.of():rules,"labels",review.labels(diagnosis)),AiReview[].class);
            var result=decisions.get(0);
            var checked=new ReviewOutcome(blocked?"BLOCK":result.decision(),blocked?local:result.findings(),result);
            verifyCurrent(rx,profile);
            db.audit(id,version,"AI_"+checked.decision(),json.valueToTree(Map.of("profile",profile,"findings",checked.findings(),"modelReview",result)).toString());
            return checked;
        }catch(RuntimeException e){
            if(blocked && e instanceof RxFailure failure && (failure.status==502 || failure.status==504)){
                // A provider failure cannot erase an explicit local contraindication.
                verifyCurrent(rx,profile);
                db.audit(id,version,"AI_BLOCK",json.valueToTree(Map.of("profile",profile,"findings",local,
                        "modelStatus","ERROR")).toString());
                return new ReviewOutcome("BLOCK",local,null);
            }
            db.audit(id,version,"AI_ERROR",json.valueToTree(Map.of("profile",profile,"findings",List.of())).toString());
            throw e;
        }
    }

    private void verifyCurrent(PrescriptionDTO rx,HealthProfileDTO profile) {
        var latest=queries.detail(rx.prescriptionId());
        require(latest!=null && latest.status()==PrescriptionStatus.DRAFT && Objects.equals(latest.version(),rx.version()),
                409,"处方已变化，请重新检查");
        require(profile.equals(access.profile(access.read(rx.encounterId()))),409,"患者资料已变化，请重新检查");
    }
}
