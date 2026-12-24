package com.neuedu.cloudhospital.modules.triage.controller;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.modules.triage.service.InterviewService.Failure;
import com.neuedu.cloudhospital.shared.api.TriageQueryApi;
import com.neuedu.cloudhospital.shared.dto.TriageSummaryDTO;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@Profile({"mysql", "prod"})
public class EncounterSummaryController {
    private final TriageQueryApi triage;

    public EncounterSummaryController(TriageQueryApi triage) {
        this.triage = triage;
    }

    @GetMapping("/api/v1/triage/encounters/{id}/summary")
    public ResponseEntity<ApiResponse<TriageSummaryDTO>> summary(@PathVariable Long id) {
        var summary = triage.findSummary(id);
        if (summary.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(new ApiResponse<>(0, "操作成功", summary.get(), UUID.randomUUID().toString()));
    }

    @ExceptionHandler(Failure.class)
    public ResponseEntity<ApiResponse<Void>> error(Failure ex) {
        return ResponseEntity.status(ex.status).body(
                new ApiResponse<>(ex.code, ex.getMessage(), null, UUID.randomUUID().toString()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> invalid() {
        return error(new Failure(400, 10001, "就诊编号无效"));
    }
}
