package com.neuedu.cloudhospital.modules.record.mapper;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import java.util.*;
import static com.neuedu.cloudhospital.modules.record.service.RecordFailure.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.modules.record.service.RecordFailure;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.sql.*;
import java.time.*;

/** 只读写三组的 emr 表。其他模块的诊断、处方通过查询接口取得，再保存为当时的快照。 */
@Repository
@Profile({"mysql","prod","record-test"})
public class RecordMapper {
    private final JdbcTemplate db;
    private final ObjectMapper json;

    public RecordMapper(JdbcTemplate db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    public String encode(Object value) {
        try { return json.writeValueAsString(value); }
        catch (JsonProcessingException e) { throw new IllegalStateException("病历序列化失败", e); }
    }

    public <T> T decode(String value, Class<T> type) {
        if (value == null) return null;
        try { return json.readValue(value, type); }
        catch (JsonProcessingException e) { throw new IllegalStateException("病历读取失败", e); }
    }

    private long insert(String sql, Object... values) {
        var keys = new GeneratedKeyHolder();
        db.update(connection -> {
            var ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i=0; i<values.length; i++) ps.setObject(i+1, values[i]);
            return ps;
        }, keys);
        return Objects.requireNonNull(keys.getKey()).longValue();
    }

    private <T> T one(String sql, RowMapper<T> mapper, Object... args) {
        return db.query(sql, mapper, args).stream().findFirst().orElseThrow(RecordFailure::missing);
    }

    private List<String> strings(String value) {
        return value == null ? null : List.of(decode(value, String[].class));
    }

    /** 患者没有健康档案时返回未知项。空数组表示医生已核实没有相关记录，两者含义不同。 */
    public HealthProfileDTO profile(long patient) {
        return db.query("SELECT * FROM emr_health_profile WHERE patient_id=?",
                (r,n) -> new HealthProfileDTO(patient, r.getString("past_history"),
                        strings(r.getString("allergies")), strings(r.getString("current_medications"))), patient)
                .stream().findFirst().orElse(new HealthProfileDTO(patient,null,null,null));
    }

    /** 先创建流程，再按执行顺序给每一步编号。页面重新打开时可按编号还原顺序。 */
    public WorkflowResult create(WorkflowRequest req, List<String> actions) {
        long id = insert("INSERT INTO emr_workflow(encounter_id,intent,rule_code,status) VALUES(?,?,?,'READY')",
                req.encounterId(),req.intent(),req.ruleCode());
        for (int i=0; i<actions.size(); i++) {
            db.update("INSERT INTO emr_step(workflow_id,step_no,action,status) VALUES(?,?,?,'READY')",
                    id,i+1,actions.get(i));
        }
        return workflow(id);
    }

    public WorkflowResult workflow(long id) {
        var steps = db.queryForList("SELECT action FROM emr_step WHERE workflow_id=? ORDER BY step_no",String.class,id);
        return one("SELECT * FROM emr_workflow WHERE id=?", (r,n) -> new WorkflowResult(id,
                r.getLong("encounter_id"),steps,r.getString("status"),r.getString("failure_reason")),id);
    }

    public String intent(long id) {
        return db.queryForObject("SELECT intent FROM emr_workflow WHERE id=?",String.class,id);
    }

    /** 用带状态条件的更新争取执行权。只有第一个把 READY 改为 RUNNING 的请求能继续。 */
    public boolean start(long id,String key) {
        if (db.update("UPDATE emr_workflow SET execute_key=?,status='RUNNING' WHERE id=? AND status='READY'",key,id)==1)
            return true;
        check(db.queryForObject("SELECT COUNT(*) FROM emr_workflow WHERE id=? AND execute_key=?",Integer.class,id,key)==1,
                "流程已执行，请刷新");
        return false;
    }

    public void step(long id,String action,String state) {
        db.update("UPDATE emr_step SET status=? WHERE workflow_id=? AND action=?",state,id,action);
    }

    public void finish(long id,String failure) {
        db.update("UPDATE emr_workflow SET status=?,failure_reason=? WHERE id=?",
                failure==null?"SUCCEEDED":"FAILED",failure,id);
    }

    public NoteResult note(NoteRequest req,String text) {
        long visit = req.clinicalInfo().encounterId();
        long id = insert("INSERT INTO emr_note(workflow_id,encounter_id,content,prescription_ids) VALUES(?,?,?,?)",
                req.workflowId(), visit, text, encode(req.prescriptionIds()));
        return new NoteResult(id,visit,text);
    }

    /** 同时核对原文所属就诊和处方集合，防止将其他就诊或旧处方的内容带入草稿。 */
    public String noteText(DraftRequest req) {
        return one("SELECT * FROM emr_note WHERE id=? AND encounter_id=?", (r,n) -> {
            var ids = List.of(decode(r.getString("prescription_ids"),Long[].class));
            check(new HashSet<>(ids).equals(new HashSet<>(req.prescriptionIds())), "处方已变化，请重新生成诊疗记录");
            return r.getString("content");
        },req.noteId(),req.encounterId());
    }

    private MedicalRecordSummaryDTO summary(ResultSet r,int n) throws SQLException {
        var time = r.getObject("archived_at",LocalDateTime.class);
        return new MedicalRecordSummaryDTO(r.getLong("id"),r.getLong("encounter_id"),r.getLong("patient_id"),
                r.getLong("doctor_id"),RecordStatus.valueOf(r.getString("status")),r.getInt("version"),
                time==null ? null : time.atOffset(ZoneOffset.ofHours(8)));
    }

    /** 草稿读当前字段，归档后读固定快照，后续资料变化不影响历史病历。 */
    public RecordResult detail(long id) {
        return one("SELECT r.*,a.snapshot FROM emr_record r LEFT JOIN emr_archive a ON a.record_id=r.id WHERE r.id=?",
                (r,n) -> {
                    var s = summary(r,n);
                    if (s.status()==RecordStatus.ARCHIVED)
                        return Objects.requireNonNull(decode(r.getString("snapshot"),RecordResult.class));
                    return new RecordResult(s, decode(r.getString("clinical_info"),ClinicalInfoDTO.class),
                            List.of(decode(r.getString("diagnoses"),DiagnosisDTO[].class)),
                            List.of(decode(r.getString("prescriptions"),PrescriptionDTO[].class)), r.getString("assessment"));
                }, id);
    }

    public boolean archived(long encounter) {
        return db.queryForObject("SELECT COUNT(*) FROM emr_record WHERE encounter_id=? AND status='ARCHIVED'",
                Integer.class,encounter)>0;
    }

    /** 初稿、医生修订和归档分别存放在三张表里，合并后按版本号排序供页面对比。 */
    public List<Revision> revisions(long id) {
        return db.query("""
                SELECT draft_response,created_at FROM emr_record WHERE id=? AND draft_response IS NOT NULL
                UNION ALL SELECT snapshot,saved_at FROM emr_record_revision WHERE record_id=?
                UNION ALL SELECT snapshot,archived_at FROM emr_archive WHERE record_id=?
                """, (r,n) -> new Revision(decode(r.getString(1),RecordResult.class),
                r.getObject(2,LocalDateTime.class).atOffset(ZoneOffset.ofHours(8))),id,id,id)
                .stream().sorted(Comparator.comparingInt(v -> v.snapshot().summary().version())).toList();
    }

    // 与病历列表保持相同的患者、医生边界。只读取可回查的既往归档快照。
    public List<RecordResult> recent(EncounterDTO visit) {
        return db.query("""
                SELECT a.snapshot FROM emr_archive a JOIN emr_record r ON r.id=a.record_id
                WHERE r.patient_id=? AND r.doctor_id=? AND r.encounter_id<>? AND r.status='ARCHIVED'
                ORDER BY a.archived_at DESC,a.id DESC LIMIT 5
                """,(r,n) -> decode(r.getString(1),RecordResult.class),
                visit.patientId(),visit.doctorId(),visit.encounterId());
    }

    public List<MedicalRecordSummaryDTO> history(long patient) {
        return db.query("SELECT * FROM emr_record WHERE patient_id=? AND status='ARCHIVED' ORDER BY id DESC",
                this::summary,patient);
    }

    /** 列表与总数共用相同筛选条件。医生范围由服务层传入，患者查询则限定本人及归档状态。 */
    public PageResult<MedicalRecordSummaryDTO> page(long patient, Long doctor, Long visit, RecordStatus status,
                                                     int page,int size) {
        var args = new ArrayList<Object>();
        String sql = " FROM emr_record WHERE patient_id=?";
        args.add(patient);
        if (doctor != null) { sql+=" AND doctor_id=?"; args.add(doctor); }
        if (visit != null) { sql+=" AND encounter_id=?"; args.add(visit); }
        if (status != null) { sql+=" AND status=?"; args.add(status.name()); }
        int total = db.queryForObject("SELECT COUNT(*)"+sql,Integer.class,args.toArray());
        args.add(size);
        args.add((long)(page-1)*size);
        var rows = db.query("SELECT id,encounter_id,patient_id,doctor_id,status,version,archived_at"+sql+
                " ORDER BY id DESC LIMIT ? OFFSET ?",this::summary,args.toArray());
        return new PageResult<>(rows,total,page,size);
    }

    /** 同一个键只能代表一次操作。请求内容相同才返回当时的响应，内容不一致返回冲突。 */
    public Optional<RecordResult> replay(boolean archive,String key,String hash) {
        String sql = archive ? "SELECT archive_hash,snapshot FROM emr_archive WHERE archive_key=?" :
                "SELECT draft_hash,draft_response FROM emr_record WHERE draft_key=?";
        return db.query(sql,(r,n) -> {
            check(hash.equals(r.getString(1)), "幂等键已用于其他请求");
            return decode(r.getString(2),RecordResult.class);
        },key).stream().findFirst();
    }

    public RecordResult draft(EncounterDTO e, DraftRequest req, List<DiagnosisDTO> dx,
                              List<PrescriptionDTO> rx,String key,String hash) {
        String text = noteText(req);
        long id = insert("""
                INSERT INTO emr_record(encounter_id,patient_id,doctor_id,note_id,clinical_info,diagnoses,
                prescriptions,assessment,status,draft_key,draft_hash) VALUES(?,?,?,?,?,?,?,?,'DRAFT',?,?)
                """,e.encounterId(),e.patientId(),e.doctorId(),req.noteId(),encode(req.clinicalInfo()),
                encode(dx),encode(rx),text,key,hash);
        var result = detail(id);
        db.update("UPDATE emr_record SET draft_response=? WHERE id=?",encode(result),id);
        return result;
    }

    /** 版本匹配才更新，保存成功后同一事务写入修订历史，避免更新成功却丢失历史。 */
    public RecordResult edit(long id,EditRequest req,List<DiagnosisDTO> dx,List<PrescriptionDTO> rx) {
        int changed = db.update("""
                UPDATE emr_record SET clinical_info=?,assessment=?,diagnoses=?,prescriptions=?,version=version+1
                WHERE id=? AND version=? AND status='DRAFT'
                """,encode(req.clinicalInfo()),req.assessment(),encode(dx),encode(rx),id,req.version());
        check(changed==1,"病历版本已变化，请刷新后重新核对");
        var result=detail(id);
        db.update("INSERT INTO emr_record_revision(record_id,version,snapshot) VALUES(?,?,?)",
                id,result.summary().version(),encode(result));
        return result;
    }

    /** 在同一个事务内锁定草稿并保存最终快照。两处使用同一归档时间和新版本号。 */
    public RecordResult archive(RecordResult draft,long operator,String key,String hash) {
        var s = draft.summary();
        var time = OffsetDateTime.now(ZoneOffset.ofHours(8)).truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        int changed = db.update("""
                UPDATE emr_record SET status='ARCHIVED',version=version+1,archived_at=?
                WHERE id=? AND version=? AND status='DRAFT'
                """,time.toLocalDateTime(),s.recordId(),s.version());
        check(changed==1,"归档版本冲突");
        var frozen = new MedicalRecordSummaryDTO(s.recordId(),s.encounterId(),s.patientId(),s.doctorId(),
                RecordStatus.ARCHIVED,s.version()+1,time);
        var snapshot = new RecordResult(frozen,draft.clinicalInfo(),draft.diagnoses(),draft.prescriptions(),draft.assessment());
        db.update("""
                INSERT INTO emr_archive(record_id,version,snapshot,operator_id,archive_key,archive_hash,archived_at)
                VALUES(?,?,?,?,?,?,?)
                """,s.recordId(),frozen.version(),encode(snapshot),operator,key,hash,time.toLocalDateTime());
        return snapshot;
    }
}
