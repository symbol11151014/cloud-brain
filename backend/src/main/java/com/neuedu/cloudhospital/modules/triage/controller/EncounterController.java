package com.neuedu.cloudhospital.modules.triage.controller;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.modules.triage.service.EncounterService;
import com.neuedu.cloudhospital.shared.dto.EncounterDTO;
import com.neuedu.cloudhospital.shared.dto.EncounterQueueItemDTO;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@Profile({"mysql", "prod"})
@RequestMapping("/api/v1/encounters")
public class EncounterController {
    private final EncounterService service;

    public EncounterController(EncounterService service) {
        this.service = service;
    }

    private <T> ApiResponse<T> ok(T value) {
        return new ApiResponse<>(0, "操作成功", value, UUID.randomUUID().toString());
    }

    @GetMapping
    public ApiResponse<PageResult<EncounterQueueItemDTO>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate visitDate,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ok(service.list(status, visitDate, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<EncounterDTO> detail(@PathVariable long id) {
        return ok(service.getEncounter(id));
    }

    @PostMapping("/{id}/start")
    public ApiResponse<EncounterDTO> start(
            @PathVariable long id, @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return ok(service.start(id, idempotencyKey));
    }

    @PostMapping("/{id}/complete")
    public ApiResponse<EncounterDTO> complete(
            @PathVariable long id, @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return ok(service.complete(id, idempotencyKey));
    }

    @ExceptionHandler(EncounterService.Failure.class)
    public ResponseEntity<ApiResponse<Void>> error(EncounterService.Failure ex) {
        return ResponseEntity.status(ex.status).body(
                new ApiResponse<>(ex.code, ex.getMessage(), null, UUID.randomUUID().toString()));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingRequestHeaderException.class})
    public ResponseEntity<ApiResponse<Void>> invalid() {
        return ResponseEntity.badRequest().body(
                new ApiResponse<>(10001, "请求参数错误", null, UUID.randomUUID().toString()));
    }
}
