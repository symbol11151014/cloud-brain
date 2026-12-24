package com.neuedu.cloudhospital.modules.record.dto;

import com.neuedu.cloudhospital.shared.dto.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public final class RecordModels {
    private RecordModels() {}

    public record Revision(RecordResult snapshot, java.time.OffsetDateTime savedAt) {}
    public record Quality(int version, List<String> findings, String advice, boolean mock) {}
    public record HistoryDigest(List<MedicalRecordSummaryDTO> sources, String summary, boolean mock) {}

    public record WorkflowRequest(@NotNull @Positive Long encounterId, @Size(max=2000) String intent,
                                  @Size(max=64) String ruleCode) {}
    public record WorkflowResult(Long workflowId, Long encounterId, List<String> steps,
                                 String status, String failureReason) {}
    public record NoteRequest(@NotNull @Positive Long workflowId, @Valid @NotNull ClinicalInfoDTO clinicalInfo,
                              @NotNull List<@NotNull @Positive Long> prescriptionIds) {}
    public record NoteResult(Long noteId, Long encounterId, String content) {}
    public record ExtractionRequest(@NotNull @Positive Long encounterId, @NotBlank @Size(max=16000) String text) {}
    public record DraftRequest(@NotNull @Positive Long encounterId, @NotNull @Positive Long noteId,
                               @Valid @NotNull ClinicalInfoDTO clinicalInfo,
                               @NotNull List<@NotNull @Positive Long> diagnosisIds,
                               @NotNull List<@NotNull @Positive Long> prescriptionIds) {}
    public record EditRequest(@Positive int version, @Valid @NotNull ClinicalInfoDTO clinicalInfo,
                              @NotBlank @Size(max=16000) String assessment,
                              @NotNull List<@NotNull @Positive Long> prescriptionIds) {}
    public record ConfirmRequest(@Positive int version, @NotNull @AssertTrue Boolean confirmed) {}
    public record RecordResult(MedicalRecordSummaryDTO summary, ClinicalInfoDTO clinicalInfo,
                               List<DiagnosisDTO> diagnoses, List<PrescriptionDTO> prescriptions,
                               String assessment) {}
}
