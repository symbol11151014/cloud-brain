package com.neuedu.cloudhospital.modules.prescription.service.impl;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

/** Optional prescription-specific model. An empty configuration keeps the existing shared client. */
@Component
@Profile({"mysql", "prod"})
public final class PrescriptionModelConfig {
    private final boolean configured;
    private final ChatModel model;

    public PrescriptionModelConfig(
            @Value("${RX_AI_MODE:}") String mode,
            @Value("${RX_AI_BASE_URL:}") String url,
            @Value("${RX_AI_API_KEY:}") String key,
            @Value("${RX_AI_MODEL:}") String modelName,
            @Value("${hospital.ai.mode:mock}") String sharedMode,
            @Value("${hospital.ai.base-url:}") String sharedUrl,
            @Value("${hospital.ai.api-key:}") String sharedKey,
            @Value("${hospital.ai.model:}") String sharedModel) {
        configured = !mode.isBlank() || !url.isBlank() || !key.isBlank() || !modelName.isBlank();
        if (!configured) { model = null; return; }
        String effectiveMode = mode.isBlank() ? sharedMode : mode;
        Assert.isTrue("mock".equals(effectiveMode) || "openai".equals(effectiveMode), "RX_AI_MODE must be mock or openai");
        if ("mock".equals(effectiveMode)) { model = null; return; }
        Assert.isTrue(url.isBlank() || url.equals(sharedUrl) || !key.isBlank(),
                "RX_AI_API_KEY is required when RX_AI_BASE_URL differs from AI_BASE_URL");
        String effectiveUrl = url.isBlank() ? sharedUrl : url;
        String effectiveKey = key.isBlank() ? sharedKey : key;
        String effectiveModel = modelName.isBlank() ? sharedModel : modelName;
        Assert.hasText(effectiveUrl, "RX_AI_BASE_URL or AI_BASE_URL is required");
        Assert.hasText(effectiveKey, "RX_AI_API_KEY or AI_API_KEY is required");
        Assert.hasText(effectiveModel, "RX_AI_MODEL or AI_MODEL is required");
        var api = OpenAiApi.builder().baseUrl(effectiveUrl).apiKey(effectiveKey).build();
        model = OpenAiChatModel.builder().openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(effectiveModel).build()).build();
    }

    public boolean configured() { return configured; }
    public ChatModel model() { return model; }
}
