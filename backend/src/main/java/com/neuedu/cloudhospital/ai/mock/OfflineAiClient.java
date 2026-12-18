package com.neuedu.cloudhospital.ai.mock;

import com.neuedu.cloudhospital.ai.client.AiClient;

public final class OfflineAiClient implements AiClient {
    @Override
    public String chat(String message) {
        return "离线示例：未调用模型，未执行任何工具。";
    }
}
