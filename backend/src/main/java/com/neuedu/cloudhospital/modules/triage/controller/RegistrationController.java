package com.neuedu.cloudhospital.modules.triage.controller;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.common.exception.BizException;
import com.neuedu.cloudhospital.modules.triage.service.InterviewService;
import com.neuedu.cloudhospital.modules.triage.service.RegistrationService;
import com.neuedu.cloudhospital.shared.dto.RegistrationDTO;
import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@Profile({"mysql", "prod"})
@RequestMapping("/api/v1/triage/registrations")
public class RegistrationController {
    public static class Input {
        @Pattern(regexp = "^[1-9][0-9]{0,18}$")
        private String sessionId;
        private boolean sessionIdProvided;
        @NotBlank @Pattern(regexp = "^[1-9][0-9]{0,18}$")
        private String scheduleId;
        @NotNull @AssertTrue
        private Boolean confirmed;

        public Input() {}

        @JsonSetter("sessionId")
        public void setSessionId(String sessionId) {
            this.sessionIdProvided = true;
            this.sessionId = sessionId;
        }

        @JsonSetter("scheduleId")
        public void setScheduleId(String scheduleId) {
            this.scheduleId = scheduleId;
        }

        @JsonSetter("confirmed")
        public void setConfirmed(Boolean confirmed) {
            this.confirmed = confirmed;
        }

        @AssertTrue
        public boolean isSessionIdValidWhenProvided() {
            return !sessionIdProvided || (sessionId != null && !sessionId.isBlank());
        }

        public String sessionId() { return sessionId; }
        public String scheduleId() { return scheduleId; }
        public Boolean confirmed() { return confirmed; }
    }

    private final RegistrationService service;

    public RegistrationController(RegistrationService service) {
        this.service = service;
    }

    private <T> ApiResponse<T> ok(T value) {
        return new ApiResponse<>(0, "操作成功", value, UUID.randomUUID().toString());
    }

    @PostMapping
    public ApiResponse<RegistrationDTO> create(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody Input input) {
        return ok(service.create(input.scheduleId(), input.sessionId(), input.confirmed(), idempotencyKey));
    }

    @GetMapping("/{id}")
    public ApiResponse<RegistrationDTO> detail(@PathVariable long id) {
        return ok(service.detail(id));
    }

    @ExceptionHandler(RegistrationService.Failure.class)
    public ResponseEntity<ApiResponse<Void>> error(RegistrationService.Failure ex) {
        return ResponseEntity.status(ex.status).body(
                new ApiResponse<>(ex.code, ex.getMessage(), null, UUID.randomUUID().toString()));
    }

    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResponse<Void>> quotaError(BizException ex) {
        var errorCode = ex.errorCode();
        return ResponseEntity.status(errorCode.status()).body(
                new ApiResponse<>(errorCode.code(), ex.getMessage(), null, UUID.randomUUID().toString()));
    }

    @ExceptionHandler(InterviewService.Failure.class)
    public ResponseEntity<ApiResponse<Void>> triageError(InterviewService.Failure ex) {
        return ResponseEntity.status(ex.status).body(
                new ApiResponse<>(ex.code, ex.getMessage(), null, UUID.randomUUID().toString()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class, MissingRequestHeaderException.class})
    public ResponseEntity<ApiResponse<Void>> invalid() {
        return ResponseEntity.badRequest().body(
                new ApiResponse<>(10001, "请求参数错误", null, UUID.randomUUID().toString()));
    }
}
