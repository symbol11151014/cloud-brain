package com.neuedu.cloudhospital.modules.triage.controller;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.result.PageResult;
import com.neuedu.cloudhospital.modules.triage.mapper.InterviewStore.Message;
import com.neuedu.cloudhospital.modules.triage.mapper.InterviewStore.SessionHistoryItem;
import com.neuedu.cloudhospital.modules.triage.service.InterviewService;
import com.neuedu.cloudhospital.modules.triage.service.InterviewService.Failure;
import com.neuedu.cloudhospital.shared.dto.TriageSummaryDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@Profile({"mysql", "prod"})
@RequestMapping("/api/v1/triage/sessions")
public class InterviewController {
    public record Input(@NotBlank @Size(max = 4000) String content) {}

    private final InterviewService service;

    public InterviewController(InterviewService service) {
        this.service = service;
    }

    private <T> ApiResponse<T> ok(T value) {
        return new ApiResponse<>(0, "操作成功", value, UUID.randomUUID().toString());
    }

    @GetMapping
    public ApiResponse<PageResult<SessionHistoryItem>> sessions(
            @RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize) {
        return ok(service.sessions(pageNum, pageSize));
    }

    @PostMapping
    public ApiResponse<InterviewService.Session> create() {
        return ok(service.create());
    }

    @PostMapping("/{id}/messages")
    public ApiResponse<Message> send(@PathVariable long id, @Valid @RequestBody Input input) {
        return ok(service.send(id, input.content()));
    }

    @GetMapping("/{id}/messages")
    public ApiResponse<PageResult<Message>> history(@PathVariable long id,
            @RequestParam(defaultValue = "1") int pageNum, @RequestParam(defaultValue = "20") int pageSize) {
        return ok(service.history(id, pageNum, pageSize));
    }

    @GetMapping("/{id}/summary")
    public ApiResponse<TriageSummaryDTO> summary(@PathVariable long id) {
        return ok(service.summary(id));
    }

    @ExceptionHandler(Failure.class)
    public ResponseEntity<ApiResponse<Void>> error(Failure ex) {
        return ResponseEntity.status(ex.status).body(
                new ApiResponse<>(ex.code, ex.getMessage(), null, UUID.randomUUID().toString()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponse<Void>> invalid() {
        return error(new Failure(400, 10001, "请求参数错误"));
    }
}
