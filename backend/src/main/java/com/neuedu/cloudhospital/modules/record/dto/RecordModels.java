package com.neuedu.cloudhospital.modules.record.dto;

import com.neuedu.cloudhospital.shared.dto.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** 三组内部的请求和响应结构。患者、就诊、诊断、处方等跨组字段沿用共同定义的 DTO。 */
public final class RecordModels {
    private RecordModels() {}

    /** 一次保存的完整病历及保存时间，用于对比初稿、修订稿和归档稿。 */
    public record Revision(RecordResult snapshot, java.time.OffsetDateTime savedAt) {}
    /** version 绑定质检对象，findings 保存规则提示，advice 保存补充意见，mock 标明是否离线。 */
    public record Quality(int version, List<String> findings, String advice, boolean mock) {}
    /** sources 的排列顺序与摘要中的引用序号对应，便于逐条查看原文。 */
    public record HistoryDigest(List<MedicalRecordSummaryDTO> sources, String summary, boolean mock) {}

    /** 医生可以直接选预设规则，也可以填写意图让系统选择流程。 */
    public record WorkflowRequest(@NotNull @Positive Long encounterId, @Size(max=2000) String intent,
                                  @Size(max=64) String ruleCode) {}
    public record WorkflowResult(Long workflowId, Long encounterId, List<String> steps,
                                 String status, String failureReason) {}
    /** 生成原文时带上页面看到的处方编号，服务端会检查处方是否已经变化。 */
    public record NoteRequest(@NotNull @Positive Long workflowId, @Valid @NotNull ClinicalInfoDTO clinicalInfo,
                              @NotNull List<@NotNull @Positive Long> prescriptionIds) {}
    public record NoteResult(Long noteId, Long encounterId, String content) {}
    public record ExtractionRequest(@NotNull @Positive Long encounterId, @NotBlank @Size(max=16000) String text) {}
    /** 建立草稿需要关联原文，并核对医生看到的诊断和处方编号。 */
    public record DraftRequest(@NotNull @Positive Long encounterId, @NotNull @Positive Long noteId,
    /** version 是编辑前的版本号。保存时服务端重新读取确认诊断，前端无需提交诊断正文。 */
                               @Valid @NotNull ClinicalInfoDTO clinicalInfo,
                               @NotNull List<@NotNull @Positive Long> diagnosisIds,
                               @NotNull List<@NotNull @Positive Long> prescriptionIds) {}
    public record EditRequest(@Positive int version, @Valid @NotNull ClinicalInfoDTO clinicalInfo,
    /** 归档必须同时提供审核的版本和明确的确认标记。 */
                              @NotBlank @Size(max=16000) String assessment,
                              @NotNull List<@NotNull @Positive Long> prescriptionIds) {}
    public record ConfirmRequest(@Positive int version, @NotNull @AssertTrue Boolean confirmed) {}
    /** 列表只需 summary，详情与版本对比还需要临床资料、诊断、处方及医生意见。 */
    public record RecordResult(MedicalRecordSummaryDTO summary, ClinicalInfoDTO clinicalInfo,
                               List<DiagnosisDTO> diagnoses, List<PrescriptionDTO> prescriptions,
                               String assessment) {}

    // 未完成表单允许空字段，只有提交正式版本时才应用完整校验。
    public record Citation(@NotNull @Positive Long sourceId,@Positive int version,@NotBlank String field) {}
    public record Buffer(@NotNull ClinicalInfoDTO clinicalInfo,@NotNull @Size(max=16000) String assessment,
                         @NotNull @Size(max=4) List<@NotNull @Valid Citation> references,
                         @NotNull @Size(max=6) List<@NotBlank String> accepted) {}
    public record SaveCopy(@Min(0) int expectedRevision,@Min(0) int baseVersion,@NotNull @Valid Buffer content) {}
    public record Commit(@Positive int expectedRevision,@Min(0) int baseVersion,@NotBlank String sourceDigest) {}
    public record Polish(@NotBlank String field,@NotBlank @Size(max=16000) String text) {}
    public record Issue(String level,String field,String message) {}
    public record Inspection(String batch,int version,List<Issue> issues,String mode) {}
    public record Decision(@NotBlank String batch,@Positive int version,@NotNull java.util.Map<@Pattern(regexp="[0-9]{1,5}") String,@NotNull @Size(max=500) String> reasons) {}
}
