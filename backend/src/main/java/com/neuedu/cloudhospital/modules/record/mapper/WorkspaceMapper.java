package com.neuedu.cloudhospital.modules.record.mapper;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.shared.dto.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import java.util.*;
import static com.neuedu.cloudhospital.modules.record.service.RecordFailure.*;

/** 工作台的数据与正式病历分开存储。调用写方法前必须取得就诊写锁。 */
@Component
@Profile({"mysql","prod","record-test"})
public record WorkspaceMapper(JdbcTemplate sql,RecordMapper records) {
    public record Copy(int revision,int baseVersion,Buffer content,String savedAt,String sourceDigest) {}

    public Optional<RecordResult> current(EncounterDTO e) {
        return sql.queryForList("SELECT id FROM emr_record WHERE encounter_id=?",Long.class,e.encounterId())
                .stream().findFirst().map(records::detail).map(r->{
                    allow(e.patientId().equals(r.summary().patientId()) && e.doctorId().equals(r.summary().doctorId()));
                    return r;
                });
    }

    public Copy copy(EncounterDTO e) {
        return sql.query("SELECT * FROM emr_working_copy WHERE encounter_id=? AND doctor_id=?",(rs,n)->{
            allow(rs.getLong("patient_id")==e.patientId());
            var body=rs.getString("payload");
            return new Copy(rs.getInt("revision"),rs.getInt("base_version"),
                    body==null?null:records.decode(body,Buffer.class),rs.getString("updated_at"),rs.getString("source_digest"));
        },e.encounterId(),e.doctorId()).stream().findFirst().orElse(new Copy(0,0,null,null,null));
    }

    // 放弃或提交也推进序号，迟到的浏览器请求不能复活旧稿。
    public int advance(EncounterDTO e,int revision,int base,Buffer body,String digest) {
        if(revision==0) sql.update("""
            INSERT INTO emr_working_copy(encounter_id,doctor_id,patient_id) VALUES(?,?,?)
            ON DUPLICATE KEY UPDATE revision=revision
            """,e.encounterId(),e.doctorId(),e.patientId());
        check(sql.update("""
            UPDATE emr_working_copy SET revision=revision+1,base_version=?,payload=?,source_digest=?
            WHERE encounter_id=? AND doctor_id=? AND patient_id=? AND revision=?
            """,base,body==null?null:records.encode(body),digest,e.encounterId(),e.doctorId(),e.patientId(),revision)==1,
                "暂存已更新，请对比两份内容");
        return revision+1;
    }

    public <T> T once(String key,String hash,Class<T> type,java.util.function.Supplier<T> action) {
        var previous=sql.query("SELECT fingerprint,response FROM emr_workspace_receipt WHERE token=?",(rs,n)->{
            check(hash.equals(rs.getString(1)),"同一请求键不能用于不同内容");
            return records.decode(rs.getString(2),type);
        },key);
        if(!previous.isEmpty()) return previous.get(0);
        T result=action.get();
        sql.update("INSERT INTO emr_workspace_receipt(token,fingerprint,response) VALUES(?,?,?)",key,hash,records.encode(result));
        return result;
    }

    public void reference(RecordResult r,Citation c,long actor,boolean modified) {
        sql.update("INSERT INTO emr_reference VALUES(?,?,?,?,?,?,?)",r.summary().recordId(),r.summary().version(),
                c.field(),c.sourceId(),c.version(),actor,modified);
    }
    public List<Map<String,Object>> references(long id,int version) {
        return sql.queryForList("""
            SELECT target_field AS field,CAST(source_record_id AS CHAR) AS sourceId,source_version AS version,modified
            FROM emr_reference WHERE record_id=? AND version=?
            """,id,version);
    }
    public List<RecordResult> history(EncounterDTO e,String word,String diagnosis,String start,String end,int page) {
        return sql.query("""
            SELECT a.snapshot FROM emr_archive a JOIN emr_record r ON a.record_id=r.id
            WHERE r.patient_id=? AND r.doctor_id=? AND r.encounter_id<>? AND r.status='ARCHIVED'
            AND LOCATE(?,CONCAT(r.clinical_info,' ',r.assessment))>0
            AND LOCATE(?,JSON_EXTRACT(r.diagnoses,'$[*].diagnosisName'))>0
            AND a.archived_at>=? AND a.archived_at<DATE_ADD(?,INTERVAL 1 DAY)
            ORDER BY a.archived_at DESC,a.id DESC LIMIT 10 OFFSET ?
            """,(rs,n)->records.decode(rs.getString(1),RecordResult.class),e.patientId(),e.doctorId(),e.encounterId(),
                word,diagnosis,start,end,(page-1)*10);
    }

    public void inspect(RecordResult r,Inspection report,String digest) {
        sql.update("""
            INSERT INTO emr_review(id,record_id,version,doctor_id,source_digest,mode,issues)
            VALUES(?,?,?,?,?,?,?)
            """,report.batch(),r.summary().recordId(),report.version(),r.summary().doctorId(),
                digest,report.mode(),records.encode(report.issues()));
    }
    public void approve(MedicalRecordSummaryDTO s,Decision d,String digest) {
        var reports=sql.query("""
            SELECT issues FROM emr_review WHERE id=? AND record_id=? AND doctor_id=? AND version=? AND source_digest=?
            """,(rs,n)->records.decode(rs.getString(1),Issue[].class),d.batch(),s.recordId(),s.doctorId(),d.version(),digest);
        check(!reports.isEmpty(),"复核已过期，请重新质检");
        Issue[] issues=reports.get(0);
        require(d.reasons().size()<=issues.length,"理由数量不符");
        for(int i=0;i<issues.length;i++) {
            check(!"BLOCK".equals(issues[i].level()),"请先解决阻断项");
            if("RISK".equals(issues[i].level())) {
                var reason=d.reasons().get(String.valueOf(i));
                require(reason!=null && !reason.isBlank() && reason.length()<=500,"请填写风险复核或人工接管理由");
            }
        }
        sql.update("UPDATE emr_review SET decisions=?,reviewed_at=NOW(3) WHERE id=?",records.encode(d.reasons()),d.batch());
    }
    public void requireApproval(MedicalRecordSummaryDTO s,String digest) {
        check(sql.queryForObject("""
            SELECT COUNT(*) FROM emr_review WHERE record_id=? AND doctor_id=? AND version=?
            AND source_digest=? AND reviewed_at IS NOT NULL
            """,Integer.class,s.recordId(),s.doctorId(),s.version(),digest)>0,"请对最新资料完成质检和复核");
    }

    public void log(long actor,long encounter,Long record,Integer version,String action,int code,String trace,String fields) {
        sql.update("""
            INSERT INTO emr_audit_event(actor_id,encounter_id,record_id,version,action,result,code,trace_id,field_names)
            VALUES(?,?,?,?,?,?,?,?,?)
            """,actor,encounter,record,version,action,code==0?"OK":"FAILED",code,trace,fields);
    }
    public List<Map<String,Object>> events(long visit,String action,String result,long before) {
        return sql.queryForList("""
            SELECT CAST(id AS CHAR) AS id,CAST(actor_id AS CHAR) AS actor,CAST(record_id AS CHAR) AS recordId,
            version,action,result,code,trace_id AS trace,field_names AS fields,CAST(created_at AS CHAR) AS eventTime
            FROM emr_audit_event WHERE encounter_id=? AND (?='' OR action=?) AND (?='' OR result=?) AND id<?
            ORDER BY id DESC LIMIT 30
            """,visit,action,action,result,result,before);
    }
}
