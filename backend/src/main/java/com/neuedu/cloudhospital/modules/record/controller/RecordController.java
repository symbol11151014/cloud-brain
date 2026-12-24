package com.neuedu.cloudhospital.modules.record.controller;

import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.*;
import java.util.*;
import static com.neuedu.cloudhospital.modules.record.service.RecordFailure.*;
import com.neuedu.cloudhospital.modules.record.service.RecordService;
import com.neuedu.cloudhospital.modules.record.service.ArchivePdf;
import org.springframework.http.*;
import com.neuedu.cloudhospital.modules.record.facade.RecordQueries;
import com.neuedu.cloudhospital.common.result.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.context.annotation.Profile;

@RestController
@RequestMapping("/api/v1/records")
@Profile({"mysql","prod","record-test"})
public class RecordController {
    private final RecordService service;
    private final RecordQueries queries;

    public RecordController(RecordService service, RecordQueries queries) {
        this.service=service;
        this.queries=queries;
    }

    private <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0,"操作成功",data,UUID.randomUUID().toString());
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

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable long id) throws java.io.IOException {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"record-"+id+".pdf\"")
                .body(ArchivePdf.export(service.detail(id)));
    }

    @GetMapping("/health-profiles/{patientId}")
    public ApiResponse<HealthProfileDTO> healthProfile(@PathVariable long patientId) {
        return ok(queries.getHealthProfile(patientId));
    }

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

    @PostMapping("/clinical-notes")
    public ApiResponse<NoteResult> generateNote(@Valid @RequestBody NoteRequest body) {
        return ok(service.note(body));
    }

    @PostMapping("/extractions")
    public ApiResponse<ClinicalInfoDTO> extractRecord(@Valid @RequestBody ExtractionRequest body) {
        return ok(service.extract(body));
    }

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

    @PostMapping("/{id}/archive")
    public ApiResponse<RecordResult> archiveRecord(@PathVariable long id, @Valid @RequestBody ConfirmRequest body, @RequestHeader("Idempotency-Key") String key) {
        return ok(service.archive(id,body,key));
    }

    @GetMapping("")
    public ApiResponse<PageResult<MedicalRecordSummaryDTO>> listRecords(@RequestParam long patientId,
            @RequestParam(required=false) Long encounterId, @RequestParam(required=false) RecordStatus status,
            @RequestParam(defaultValue="1") int pageNum, @RequestParam(defaultValue="20") int pageSize) {
        return ok(service.list(patientId,encounterId,status,pageNum,pageSize));
    }
}
