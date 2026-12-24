package com.neuedu.cloudhospital.modules.record.controller;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import java.util.*;
import static com.neuedu.cloudhospital.modules.record.service.RecordFailure.*;
import com.neuedu.cloudhospital.modules.record.service.RecordService;
import com.neuedu.cloudhospital.modules.record.service.Workspace;
import com.neuedu.cloudhospital.modules.record.service.ArchivePdf;
import org.springframework.http.*;
import com.neuedu.cloudhospital.modules.record.facade.RecordQueries;
import com.neuedu.cloudhospital.common.result.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.context.annotation.Profile;

/** 病历 HTTP 入口。这里接收和校验请求，权限、版本及归档规则由 RecordService 处理。 */
@RestController
@RequestMapping("/api/v1/records")
@Profile({"mysql","prod","record-test"})
public class RecordController {
    private final Workspace desk;
    private final RecordService service;
    private final RecordQueries queries;

    public RecordController(RecordService service, RecordQueries queries,Workspace desk) {
        this.desk=desk;
        this.service=service;
        this.queries=queries;
    }

    private <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0,"操作成功",data,Workspace.trace());
    }

    private static final String VISIT="/encounters/{visit}";

    @GetMapping(VISIT+"/working-copy")
    public Object load(@PathVariable long visit) { return ok(desk.load(visit)); }

    @PutMapping(VISIT+"/working-copy")
    public Object save(@PathVariable long visit,@Valid @RequestBody SaveCopy body,@RequestHeader("Idempotency-Key") String key) {
        return ok(desk.save(visit,body,key));
    }

    @DeleteMapping(VISIT+"/working-copy")
    public Object discard(@PathVariable long visit,@RequestParam int expectedRevision,@RequestHeader("Idempotency-Key") String key) {
        return ok(desk.discard(visit,expectedRevision,key));
    }

    @PostMapping(VISIT+"/commit")
    public Object commit(@PathVariable long visit,@Valid @RequestBody Commit body,@RequestHeader("Idempotency-Key") String key) {
        return ok(desk.commit(visit,body,key));
    }

    @PostMapping(VISIT+"/polish")
    public Object polish(@PathVariable long visit,@Valid @RequestBody Polish body) { return ok(desk.polish(visit,body)); }

    @PostMapping("/{id}/inspection")
    public Object inspect(@PathVariable long id,@RequestParam int version,@RequestParam(defaultValue="false") boolean manual) {
        return ok(desk.inspect(service.doctorCopy(id),version,manual));
    }

    @PostMapping("/{id}/reviews")
    public Object review(@PathVariable long id,@Valid @RequestBody Decision body,@RequestHeader("Idempotency-Key") String key) {
        return ok(desk.approve(service.doctorCopy(id),body,key));
    }

    @GetMapping(VISIT+"/history")
    public Object history(@PathVariable long visit,@RequestParam(defaultValue="") String word,
            @RequestParam(defaultValue="") String diagnosis,@RequestParam(defaultValue="1900-01-01") java.time.LocalDate start,
            @RequestParam(defaultValue="9999-12-30") java.time.LocalDate end,@RequestParam(defaultValue="1") int page) {
        return ok(desk.history(visit,word,diagnosis,start.toString(),end.toString(),page));
    }

    @GetMapping(VISIT+"/audit-events")
    public Object events(@PathVariable long visit,@RequestParam(defaultValue="") String action,
            @RequestParam(defaultValue="") String result,@RequestParam(defaultValue="9223372036854775807") long before) {
        return ok(desk.events(visit,action,result,before));
    }

    // 仅供 record 页面使用，不改动联合开发的请求和响应结构。
    @PostMapping("/{id}/quality")
    public ApiResponse<Quality> quality(@PathVariable long id,@RequestParam int version) {
        return ok(service.quality(id,version));
    }

    @PostMapping("/encounters/{encounterId}/history-digest")
    public ApiResponse<HistoryDigest> historyDigest(@PathVariable long encounterId) {
        return ok(service.historyDigest(encounterId));
    }

    @GetMapping("/{id}/revisions")
    public ApiResponse<List<Revision>> revisions(@PathVariable long id) {
        return ok(service.revisions(id));
    }

    /** 先沿用详情查询的权限检查，再导出归档病历。禁止浏览器缓存含患者资料的文件响应。 */
    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable long id) throws java.io.IOException {
        var r=service.detail(id);
        var pdf=ArchivePdf.export(r);
        desk.audit(r.summary().encounterId(),r.summary(),"导出 PDF","");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"record-"+id+".pdf\"")
                .body(pdf);
    }

    @GetMapping("/health-profiles/{patientId}")
    public ApiResponse<HealthProfileDTO> healthProfile(@PathVariable long patientId) {
        return ok(queries.getHealthProfile(patientId));
    }

    /** 创建诊疗计划和执行计划是两次操作，创建后可先向医生展示步骤。 */
    @PostMapping("/workflows")
    public ApiResponse<WorkflowResult> createWorkflow(@Valid @RequestBody WorkflowRequest body) {
        return ok(service.create(body));
    }

    @PostMapping("/workflows/{id}/execute")
    public ApiResponse<WorkflowResult> executeWorkflow(@PathVariable long id, @RequestHeader("Idempotency-Key") String key) {
        return ok(service.execute(id,key));
    }

    @GetMapping("/workflows/{id}")
    public ApiResponse<WorkflowResult> workflowDetail(@PathVariable long id) {
        return ok(service.workflow(id));
    }

    /** 这里只生成原文，医生还可以提取、核对临床字段后再建立草稿。 */
    @PostMapping("/clinical-notes")
    public ApiResponse<NoteResult> generateNote(@Valid @RequestBody NoteRequest body) {
        return ok(service.note(body));
    }

    @PostMapping("/extractions")
    public ApiResponse<ClinicalInfoDTO> extractRecord(@Valid @RequestBody ExtractionRequest body) {
        return ok(service.extract(body));
    }

    /** 创建草稿需要幂等键，网络重试时沿用同一个键。 */
    @PostMapping("/drafts")
    public ApiResponse<RecordResult> draftRecord(@Valid @RequestBody DraftRequest body, @RequestHeader("Idempotency-Key") String key) {
        return ok(service.draft(body,key));
    }

    @PutMapping("/{id}")
    public ApiResponse<RecordResult> editRecord(@PathVariable long id, @Valid @RequestBody EditRequest body) {
        return ok(service.edit(id,body));
    }

    @GetMapping("/{id}")
    public ApiResponse<RecordResult> recordDetail(@PathVariable long id) {
        return ok(service.detail(id));
    }

    /** 归档只锁定病历。医生之后点击完成就诊时，页面再调用一组的就诊接口。 */
    @PostMapping("/{id}/archive")
    public ApiResponse<RecordResult> archiveRecord(@PathVariable long id, @Valid @RequestBody ConfirmRequest body, @RequestHeader("Idempotency-Key") String key) {
        return ok(service.archive(id,body,key));
    }

    /** 返回分页摘要。二组的历史病历面板先查归档列表，点开一条后再请求详情。 */
    @GetMapping("")
    public ApiResponse<PageResult<MedicalRecordSummaryDTO>> listRecords(@RequestParam long patientId,
            @RequestParam(required=false) Long encounterId, @RequestParam(required=false) RecordStatus status,
            @RequestParam(defaultValue="1") int pageNum, @RequestParam(defaultValue="20") int pageSize) {
        return ok(service.list(patientId,encounterId,status,pageNum,pageSize));
    }
}
