package com.neuedu.cloudhospital.modules.triage.controller;

import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.modules.triage.service.InterviewService.Failure;
import com.neuedu.cloudhospital.modules.triage.service.RecommendationService;
import com.neuedu.cloudhospital.modules.triage.service.RecommendationService.DepartmentMatch;
import com.neuedu.cloudhospital.modules.triage.service.RecommendationService.DoctorMatch;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@Profile("mysql")
@RequestMapping("/api/v1/triage/sessions/{id}")
public class RecommendationController {
    public record Filter(@NotNull @Pattern(regexp = "[1-9][0-9]{0,18}") String departmentId,
                         @NotNull LocalDate visitDate) {}

    private final RecommendationService recommendations;

    public RecommendationController(RecommendationService recommendations) {
        this.recommendations = recommendations;
    }

    @PostMapping("/departments")
    public ApiResponse<List<DepartmentMatch>> departments(@PathVariable long id) {
        return new ApiResponse<>(0, "操作成功", recommendations.departments(id), UUID.randomUUID().toString());
    }

    @PostMapping("/doctors")
    public ApiResponse<List<DoctorMatch>> doctors(@PathVariable long id, @Valid @RequestBody Filter filter) {
        var matches = recommendations.doctors(id, Long.parseLong(filter.departmentId()), filter.visitDate());
        return new ApiResponse<>(0, "操作成功", matches, UUID.randomUUID().toString());
    }

    @ExceptionHandler(Failure.class)
    public ResponseEntity<ApiResponse<Void>> error(Failure ex) {
        return ResponseEntity.status(ex.status).body(
                new ApiResponse<>(ex.code, ex.getMessage(), null, UUID.randomUUID().toString()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class, NumberFormatException.class})
    public ResponseEntity<ApiResponse<Void>> invalid() {
        return error(new Failure(400, 10001, "请求参数错误"));
    }
}
