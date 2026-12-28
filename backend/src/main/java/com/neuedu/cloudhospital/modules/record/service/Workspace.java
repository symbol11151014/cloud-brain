package com.neuedu.cloudhospital.modules.record.service;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.modules.record.mapper.*;
import com.neuedu.cloudhospital.modules.record.ai.tool.RecordAI;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import java.util.function.Function;
import static com.neuedu.cloudhospital.modules.record.service.RecordFailure.*;

/** 只从登录态和就诊关系派生身份。暂存可缺字段，正式提交和归档必须重新检查。 */
@Service
@Profile({"mysql","prod","record-test"})
public record Workspace(RecordAccess access,RecordMapper db,WorkspaceMapper store,RecordAI ai,
                        TransactionTemplate tx,jakarta.validation.Validator validator) {
    static final Set<String> FIELDS=Set.of("chiefComplaint","presentIllness","treatmentHistory","physicalExamination");
    public static String trace() {
        var attrs=org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if(attrs==null) return UUID.randomUUID().toString();
        if(attrs.getAttribute("emr.trace",0)==null) attrs.setAttribute("emr.trace",UUID.randomUUID().toString(),0);
        return attrs.getAttribute("emr.trace",0).toString();
    }
    public void audit(long visit,MedicalRecordSummaryDTO s,String action,String fields) {
        store.log(access.user().userId(),visit,s==null?null:s.recordId(),s==null?null:s.version(),action,0,trace(),fields);
    }
    private String hash(Object value) {
        try {
            return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(db.encode(value).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch(java.security.NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
    public record Source(List<DiagnosisDTO> diagnoses,List<PrescriptionDTO> prescriptions,String digest) {}
    public Source source(EncounterDTO e) {
        long v=e.encounterId();
        var dx=access.confirmed(v);
        var rx=access.medications(v);
        var summary=access.triage().getObject().findSummary(v);
        summary.ifPresent(t->allow(Objects.equals(v,t.encounterId())));
        return new Source(dx,rx,hash(Arrays.asList("rules-1",dx,rx,db.profile(e.patientId()),summary.orElse(null))));
    }
    private EncounterDTO active(long v) {
        var e=access.active(v);
        check(!db.archived(v),"病历已归档");
        return e;
    }
    private <T> T write(long v,String key,Object request,Class<T> type,Function<EncounterDTO,T> work) {
        var actor=access.doctor(v);
        require(key!=null && !key.isBlank(),"缺少幂等键");
        String token=hash(List.of(access.user().userId(),key));
        return access.encounters().getObject().withWriteLock(v,locked->tx.execute(status->{
            allow(actor.doctorId().equals(locked.doctorId()) && actor.patientId().equals(locked.patientId())
                    && locked.encounterId()==v);
            return store.once(token,hash(List.of(v,request.getClass().getName(),request)),type,()->work.apply(active(v)));
        }));
    }
    public Map<String,Object> load(long v) {
        var e=access.doctor(v);
        var current=store.current(e);
        var copy=store.copy(e);
        var result=new HashMap<String,Object>();
        result.put("copy",copy);
        result.put("baseVersion",current.map(r->r.summary().version()).orElse(0));
        if(!db.archived(v)) result.put("source",source(e));
        current.ifPresent(r->{
            result.put("formal",r);
            var s=r.summary();
            result.put("references",store.references(s.recordId(),s.version()-(s.status()==RecordStatus.ARCHIVED?1:0)));
        });
        audit(v,current.map(RecordResult::summary).orElse(null),copy.content()==null?"读取工作台":"读取可恢复暂存","");
        return result;
    }
    public int save(long v,SaveCopy req,String key) {
        return write(v,key,req,Integer.class,e->{
            var current=store.current(e);
            check(current.map(r->r.summary().version()).orElse(0)==req.baseVersion(),"正式版本变化，请对比后保存");
            var body=req.content();
            require(body.references().stream().map(Citation::field).distinct().count()==body.references().size()
                    && body.references().stream().allMatch(c->FIELDS.contains(c.field())),"引用字段无效或重复");
            allow(Objects.equals(body.clinicalInfo().encounterId(),v));
            require(db.encode(body).length()<=64000 && body.accepted().stream()
                    .allMatch(f->FIELDS.contains(f)||f.equals("assessment")||f.equals("vitalSigns")),"暂存内容无效");
            var copy=store.copy(e);
            check(copy.revision()==req.expectedRevision(),"暂存已更新，请对比后保存");
            int rev=store.advance(e,req.expectedRevision(),req.baseVersion(),body,copy.sourceDigest());
            audit(v,current.map(RecordResult::summary).orElse(null),"自动暂存","");
            return rev;
        });
    }
    public int discard(long v,int revision,String key) {
        return write(v,key,revision,Integer.class,e->{
            var copy=store.copy(e);
            check(copy.revision()==revision,"暂存变化，请先对比");
            audit(v,null,"放弃暂存","");
            return store.advance(e,revision,copy.baseVersion(),null,copy.sourceDigest());
        });
    }
    private String field(ClinicalInfoDTO c,String f) {
        return switch(f) {
            case "chiefComplaint" -> c.chiefComplaint();
            case "presentIllness" -> c.presentIllness();
            case "treatmentHistory" -> c.treatmentHistory();
            case "physicalExamination" -> c.physicalExamination();
            default -> throw new RecordFailure(400,10001,"字段不允许引用");
        };
    }
    public void saved(EncounterDTO e,RecordResult r,String digest,String fields) {
        store.advance(e,store.copy(e).revision(),r.summary().version(),null,digest);
        audit(e.encounterId(),r.summary(),"保存版本",fields);
    }
    public void clean(EncounterDTO e) {
        check(store.copy(e).content()==null,"存在未提交暂存，请恢复或放弃后再操作");
    }
    public record Committed(RecordResult record,int revision) {}
    public Committed commit(long v,Commit req,String key) {
        return write(v,key,req,Committed.class,e->{
            var copy=store.copy(e);
            var b=copy.content();
            check(b!=null && copy.revision()==req.expectedRevision() && copy.baseVersion()==req.baseVersion(),"暂存变化，请重新核对");
            var c=b.clinicalInfo();
            require(validator.validate(c).isEmpty() && !b.assessment().isBlank()
                    && b.assessment().getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=65535,"请完整填写临床资料和诊疗意见");
            var src=source(e);
            check(src.digest().equals(req.sourceDigest()),"来源已变化，请刷新并核对");
            var ids=src.prescriptions().stream().map(PrescriptionDTO::prescriptionId).toList();
            var current=store.current(e);
            check(current.map(r->r.summary().version()).orElse(0)==req.baseVersion(),"正式版本变化，请重新核对");
            RecordResult r;
            if(current.isEmpty()) {
                // 医生确认的实际原文单独留存，避免沿用修改前的 AI 原文。
                var w=db.create(new WorkflowRequest(v,null,"MANUAL"),List.of());
                db.finish(w.workflowId(),null);
                var note=db.note(new NoteRequest(w.workflowId(),c,ids),b.assessment());
                var draft=new DraftRequest(v,note.noteId(),c,src.diagnoses().stream().map(DiagnosisDTO::diagnosisId).toList(),ids);
                r=db.draft(e,draft,src.diagnoses(),src.prescriptions(),hash(List.of("workspace",access.user().userId(),key)),hash(draft));
            } else {
                r=db.edit(current.get().summary().recordId(),new EditRequest(req.baseVersion(),c,b.assessment(),ids),
                        src.diagnoses(),src.prescriptions());
            }
            for(var ref:b.references()) {
                var original=db.detail(ref.sourceId());
                var s=original.summary();
                allow(s.status()==RecordStatus.ARCHIVED && s.patientId().equals(e.patientId())
                        && s.doctorId().equals(e.doctorId()) && s.encounterId()!=v && s.version()==ref.version());
                String old=field(original.clinicalInfo(),ref.field());
                require(old!=null && !old.isBlank(),"来源字段为空");
                store.reference(r,ref,access.user().userId(),!old.equals(field(c,ref.field())));
                audit(v,r.summary(),"历史引用",ref.field());
            }
            if(!b.accepted().isEmpty()) audit(v,r.summary(),"采纳建议",String.join(",",b.accepted()));
            var changed=new ArrayList<String>();
            for(String f:FIELDS) if(current.isEmpty() || !Objects.equals(field(current.get().clinicalInfo(),f),field(c,f))) changed.add(f);
            if(current.isEmpty() || !Objects.equals(current.get().clinicalInfo().vitalSigns(),c.vitalSigns())) changed.add("vitalSigns");
            if(current.isEmpty() || !current.get().assessment().equals(b.assessment())) changed.add("assessment");
            saved(e,r,src.digest(),String.join(",",changed));
            return new Committed(r,copy.revision()+1);
        });
    }
    public Map<String,Object> polish(long v,Polish p) {
        active(v);
        require(FIELDS.contains(p.field())||"assessment".equals(p.field()),"不支持此字段");
        var result=ai.polish(p.text());
        audit(v,null,"智能润色",p.field());
        return result;
    }
    public List<RecordResult> history(long v,String word,String dx,String from,String to,int page) {
        var e=access.doctor(v);
        access.patient(e.patientId());
        require(page>0 && page<=10000 && word.length()<=100 && dx.length()<=100 && from.compareTo(to)<=0,"检索条件无效");
        audit(v,null,"检索历史","");
        return store.history(e,word,dx,from,to,page);
    }
    public List<Map<String,Object>> events(long v,String action,String result,long before) {
        access.doctor(v);
        require(action.length()<=48 && Set.of("","OK","FAILED").contains(result) && before>0,"筛选参数无效");
        return store.events(v,action,result,before);
    }
    private void baseline(EncounterDTO e,RecordResult r,Source src) {
        clean(e);
        check(r.diagnoses().equals(src.diagnoses()) && r.prescriptions().equals(src.prescriptions()),"诊断或处方变化，请刷新并保存");
        check(!access.prescriptions().getObject().hasDrafts(e.encounterId()),"存在未处理处方草稿");
        var copy=store.copy(e);
        check(copy.sourceDigest()==null || copy.sourceDigest().equals(src.digest()),"健康资料或导诊变化，请重新保存");
    }
    public Inspection inspect(RecordResult r,int version,boolean manual) {
        var s=r.summary();
        long v=s.encounterId();
        var e=active(v);
        check(version==s.version(),"病历版本已更新");
        var src=source(e);
        var issues=new ArrayList<Issue>();
        try { baseline(e,r,src); }
        catch(RecordFailure ex) {
            if(ex.status!=409) throw ex;
            issues.add(new Issue("BLOCK","sources",ex.getMessage()));
        }
        issues.addAll(documentChecks(r));
        var report=ai.inspect(r,db.profile(s.patientId()),List.of(),manual);
        for(String flag:report.findings()) {
            String f=flag.startsWith("主诉")?"chiefComplaint":flag.startsWith("现病史")?"presentIllness":
                    flag.startsWith("体格")?"physicalExamination":"assessment";
            boolean block=flag.startsWith("主诉")||flag.startsWith("现病史")||flag.startsWith("诊疗意见待");
            issues.add(new Issue(block?"BLOCK":flag.startsWith("体格")?"TIP":"RISK",f,flag));
        }
        if(manual) issues.add(new Issue("RISK","assessment","人工接管，请说明原因和核对结果"));
        else if(!report.mock()) issues.add(new Issue("RISK","assessment",report.advice()));
        var batch=new Inspection(UUID.randomUUID().toString(),version,issues,manual?"MANUAL":report.mock()?"MOCK":"AI");
        check(db.detail(s.recordId()).summary().version()==version && source(active(v)).digest().equals(src.digest()),"质检期间来源变化");
        tx.executeWithoutResult(status->{
            store.inspect(r,batch,src.digest());
            audit(v,s,manual?"人工接管":"分级质检","");
        });
        return batch;
    }
    public String approve(RecordResult r,Decision d,String key) {
        var s=r.summary();
        return write(s.encounterId(),key,d,String.class,e->{
            var src=source(e);
            check(s.version()==d.version() && db.detail(s.recordId()).summary().version()==d.version(),"请复核当前版本");
            baseline(e,r,src);
            store.approve(s,d,src.digest());
            audit(e.encounterId(),s,"医生复核","");
            return d.batch();
        });
    }
    // 模板占位符不能进入归档。只检查文书完整性，不替代医生判断临床数值。
    static List<Issue> documentChecks(RecordResult r) {
        var c=r.clinicalInfo();
        var issues=new ArrayList<Issue>();
        var fields=new LinkedHashMap<String,String>();
        fields.put("chiefComplaint",c.chiefComplaint());
        fields.put("presentIllness",c.presentIllness());
        fields.put("physicalExamination",c.physicalExamination());
        fields.put("treatmentHistory",c.treatmentHistory());
        fields.put("assessment",r.assessment());
        fields.forEach((field,value)->{
            if(value!=null && value.contains("【待填写】"))
                issues.add(new Issue("BLOCK",field,"模板仍有【待填写】内容，请补全或删除不适用栏目"));
        });
        var unique=new HashSet<String>();
        if(c.vitalSigns()!=null) for(var sign:c.vitalSigns()) {
            String name=Objects.toString(sign.name(),"").strip().toLowerCase(Locale.ROOT);
            if(!name.isEmpty() && !unique.add(name)) {
                issues.add(new Issue("RISK","vitalSigns","存在同名体征，请核对是否重复录入或注明测量时间"));
                break;
            }
        }
        return issues;
    }
    public void reviewed(RecordResult r) {
        check(documentChecks(r).stream().noneMatch(i->"BLOCK".equals(i.level())),"模板仍有未填写内容");
        var e=active(r.summary().encounterId());
        var src=source(e);
        baseline(e,r,src);
        store.requireApproval(r.summary(),src.digest());
    }
}
