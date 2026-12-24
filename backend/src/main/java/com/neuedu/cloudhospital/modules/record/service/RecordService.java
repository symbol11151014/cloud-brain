package com.neuedu.cloudhospital.modules.record.service;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import java.util.*;
import static com.neuedu.cloudhospital.modules.record.service.RecordFailure.*;
import com.neuedu.cloudhospital.modules.record.ai.tool.RecordAI;
import com.neuedu.cloudhospital.modules.record.mapper.RecordMapper;
import com.neuedu.cloudhospital.common.result.PageResult;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.function.Function;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** 病历业务入口。按创建流程、生成原文、建立草稿、医生审核、归档的顺序阅读即可。 */
@Service
@Profile({"mysql","prod","record-test"})
public class RecordService {
    private final Workspace workspace;
    private final RecordMapper db;
    private final RecordAccess access;
    private final RecordAI ai;
    private final TransactionTemplate tx;

    public RecordService(RecordMapper db,RecordAccess access,RecordAI ai,TransactionTemplate tx,Workspace workspace) {
        this.workspace=workspace;
        this.db=db;
        this.access=access;
        this.ai=ai;
        this.tx=tx;
    }

    /** 对请求内容计算摘要，供重试时核对内容是否变化。原始请求无需拼进幂等键。 */
    private String hash(Object input) {
        try {
            byte[] bytes=db.encode(input).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    /** 把操作人和请求键一起计算，防止不同账号使用同一个键时取到对方的结果。 */
    private String key(String value) {
        require(value!=null && !value.isBlank(),"缺少幂等键");
        return hash(List.of(access.user().userId(),value));
    }

    /** 就诊仍在进行时也可能已归档，所以需要同时检查就诊状态和病历状态。 */
    private EncounterDTO open(long visit) {
        var e=access.active(visit);
        check(!db.archived(visit),"病历已归档");
        return e;
    }

    /** 借用一组的就诊写锁，在回调事务里核对身份并写入。二组写处方也要使用同一把锁。 */
    private <T> T locked(long visit,Function<EncounterDTO,T> work) {
        return access.encounters().getObject().withWriteLock(visit,
                e -> tx.execute(s -> {
                    allow(e.encounterId()==visit && Objects.equals(access.user().doctorId(),e.doctorId()));
                    allow(Objects.equals(access.doctor(visit).patientId(),e.patientId()));
                    return work.apply(e);
                }));
    }

    public WorkflowResult create(WorkflowRequest req) {
        long visit=req.encounterId();
        open(visit);
        var plan=ai.plan(req);
        return locked(visit,e -> {
            open(visit);
            workspace.audit(visit,null,"创建流程","");
            return db.create(req,plan);
        });
    }

    public WorkflowResult workflow(long id) {
        var w=db.workflow(id);
        access.doctor(w.encounterId());
        return w;
    }

    /** 只启动处于 READY 的流程。重试时核对原请求键并返回已有进度，避免再次执行全部步骤。 */
    public WorkflowResult execute(long id,String header) {
        var w=workflow(id);
        long visit=w.encounterId();
        String token=key(header);
        if (!w.status().equals("READY")) {
            db.start(id,token);
            return workflow(id);
        }
        var e=open(visit);
        if (!db.start(id,token)) return workflow(id);
        for(String action:w.steps()) {
            try {
                db.step(id,action,"RUNNING");
                switch(action) {
                    case "健康资料" -> db.profile(e.patientId());
                    case "历史病历" -> db.history(e.patientId());
                    // 直接挂号没有导诊摘要也能继续。若返回了摘要，必须属于本次就诊。
                    case "导诊摘要" -> access.triage().getObject().findSummary(visit)
                            .ifPresent(t -> allow(Objects.equals(t.encounterId(),visit)));
                    case "核对处方" -> access.medications(visit);
                    default -> throw new RecordFailure(422,10022,"不支持的步骤");
                }
                db.step(id,action,"SUCCEEDED");
            } catch (RuntimeException ex) {
                db.step(id,action,"FAILED");
                db.finish(id,action+"执行失败");
                throw ex;
            }
        }
        db.finish(id,null);
        workspace.audit(visit,null,"执行流程","");
        return workflow(id);
    }

    private List<PrescriptionDTO> match(long visit,List<Long> ids) {
        var rx=access.medications(visit);
        check(rx.stream().map(PrescriptionDTO::prescriptionId).toList().equals(ids.stream().sorted().toList()),
                "处方变化，请刷新后核对");
        return rx;
    }

    /** 生成原文可能耗时，先读取诊断和处方，生成后再加锁复查。期间有变化就请医生重试。 */
    public NoteResult note(NoteRequest req) {
        var w=workflow(req.workflowId());
        check(w.status().equals("SUCCEEDED"),"请先成功执行诊疗流程");
        long visit=w.encounterId();
        allow(req.clinicalInfo().encounterId()==visit);
        var e=open(visit);
        var rx=match(visit,req.prescriptionIds());
        var dx=access.confirmed(visit);
        var content=ai.note(req.clinicalInfo(),db.profile(e.patientId()),rx,dx,db.intent(w.workflowId()));
        return locked(visit,current -> {
            open(visit);
            check(dx.equals(access.confirmed(visit)) && rx.equals(access.medications(visit)),
                    "生成期间资料变化，请重新生成");
            workspace.audit(visit,null,"生成原文","");
            return db.note(req,content);
        });
    }

    public ClinicalInfoDTO extract(ExtractionRequest req) {
        open(req.encounterId());
        var result=ai.extract(req);
        workspace.audit(req.encounterId(),null,"结构化提取","");
        return result;
    }

    /** 同一请求重试先回放初稿。首次建档时，用服务端的确认结果核对页面提交的编号。 */
    public RecordResult draft(DraftRequest req,String header) {
        long visit=req.encounterId();
        allow(req.clinicalInfo().encounterId()==visit);
        access.doctor(visit);
        String token=key(header), fingerprint=hash(req);
        return locked(visit,e -> db.replay(false,token,fingerprint).orElseGet(() -> {
            open(visit);
            var dx=access.confirmed(visit);
            check(dx.stream().map(DiagnosisDTO::diagnosisId).toList().equals(req.diagnosisIds().stream().sorted().toList()),
                    "诊断变化，请刷新后核对");
            workspace.clean(e);
            var r=db.draft(e,req,dx,match(visit,req.prescriptionIds()),token,fingerprint);
            workspace.saved(e,r,workspace.source(e).digest(),"clinicalInfo,assessment");
            return r;
        }));
    }

    /** 患者只能看自己的归档病历。医生查看草稿或归档时都要核对接诊关系。 */
    public RecordResult detail(long id) {
        var u=access.user();
        var result=db.detail(id);
        var s=result.summary();
        if(u.role()==Role.PATIENT) {
            allow(Objects.equals(s.patientId(),u.patientId()) && s.status()==RecordStatus.ARCHIVED);
        } else {
            var visit=access.doctor(s.encounterId());
            allow(Objects.equals(s.doctorId(),u.doctorId()) && Objects.equals(visit.patientId(),s.patientId()));
        }
        workspace.audit(s.encounterId(),s,"查看病历","");
        return result;
    }

    public PageResult<MedicalRecordSummaryDTO> list(long patient,Long visit,RecordStatus status,int page,int size) {
        access.patient(patient);
        require(page>0 && size>0 && size<=100,"分页参数不合法");
        var u=access.user();
        boolean self=u.role()==Role.PATIENT;
        if(self) allow(status==null || status==RecordStatus.ARCHIVED);
        return db.page(patient,self?null:u.doctorId(),visit,self?RecordStatus.ARCHIVED:status,page,size);
    }

    /** 保存时重新读取二组的诊断和处方，由数据库版本条件阻止旧页面覆盖新修改。 */
    public RecordResult edit(long id,EditRequest req) {
        long visit=detail(id).summary().encounterId();
        allow(req.clinicalInfo().encounterId()==visit);
        access.doctor(visit);
        return locked(visit,e -> {
            open(visit);
            workspace.clean(e);
            var r=db.edit(id,req,access.confirmed(visit),match(visit,req.prescriptionIds()));
            workspace.saved(e,r,workspace.source(e).digest(),"clinicalInfo,assessment");
            return r;
        });
    }

    public RecordResult doctorCopy(long id) {
        allow(access.user().role()==Role.DOCTOR);
        return detail(id);
    }

    public List<Revision> revisions(long id) {
        var s=doctorCopy(id).summary();
        workspace.audit(s.encounterId(),s,"对比版本","");
        return db.revisions(id);
    }

    /** 从就诊编号确定患者和接诊医生，避免客户端任意指定患者来生成摘要。 */
    public HistoryDigest historyDigest(long visit) {
        var encounter=access.doctor(visit);
        access.patient(encounter.patientId());
        var result=ai.digest(db.recent(encounter));
        workspace.audit(visit,null,"历史摘要","");
        return result;
    }

    /** 质检只针对已保存的版本。模型返回后再次检查版本，避免把旧意见显示在新病历上。 */
    public Quality quality(long id,int version) {
        var record=doctorCopy(id);
        var summary=record.summary();
        long visit=summary.encounterId();
        open(visit);
        check(summary.version()==version,"病历已更新，请加载最新版本");
        var findings=new ArrayList<String>();
        if (!record.diagnoses().equals(access.confirmed(visit))) findings.add("确认诊断已变化，请刷新草稿");
        if (!record.prescriptions().equals(access.medications(visit))) findings.add("确认处方已变化，请刷新草稿");
        if (access.prescriptions().getObject().hasDrafts(visit)) findings.add("存在未处理的处方草稿");
        var result=ai.quality(record,db.profile(summary.patientId()),findings);
        check(doctorCopy(id).summary().version()==version,"质检期间版本变化，请重新加载");
        workspace.audit(visit,summary,"质检建议","");
        return result;
    }

    /** 归档前检查医生审核的版本、未处理处方以及当前诊断和处方是否仍与草稿一致。 */
    private void review(RecordResult draft,int version) {
        var s=draft.summary();
        long visit=s.encounterId();
        open(visit);
        check(s.status()==RecordStatus.DRAFT && s.version()==version,"病历已变更，请重新审核");
        check(!access.prescriptions().getObject().hasDrafts(visit),"仍有未处理的处方草稿");
        check(draft.diagnoses().equals(access.confirmed(visit)),"诊断已变化，请重新保存草稿并审核");
        check(draft.prescriptions().equals(access.medications(visit)),"处方已变化，请重新保存草稿并审核");
        workspace.reviewed(draft);
    }

    /** 调用工具前先检查一次，工具回调取得就诊锁后再检查一次，覆盖等待模型期间的变化。 */
    public RecordResult archive(long id,ConfirmRequest req,String header) {
        require(Boolean.TRUE.equals(req.confirmed()),"请先审核确认");
        var draft=detail(id);
        long visit=draft.summary().encounterId();
        access.doctor(visit);
        long operator=access.user().userId();
        String token=key(header), fingerprint=hash(List.of(id,req));
        var replay=db.replay(true,token,fingerprint);
        // 网络中断后重发同一请求时，即使病历已锁定也应返回当时的成功结果。
        if (replay.isPresent()) return replay.get();
        review(draft,req.version());
        return ai.archive(id,req.version(),() -> locked(visit,e ->
                db.replay(true,token,fingerprint).orElseGet(() -> {
                    var current=detail(id);
                    review(current,req.version());
                    var archived=db.archive(current,operator,token,fingerprint);
                    workspace.audit(visit,archived.summary(),"病历归档","");
                    return archived;
                })));
    }
}
