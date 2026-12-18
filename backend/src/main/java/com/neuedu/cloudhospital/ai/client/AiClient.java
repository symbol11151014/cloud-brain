package com.neuedu.cloudhospital.ai.client;

/** 通用文本入口。工具只允许在各模块经过授权的场景中显式绑定。 */
public interface AiClient {
    String chat(String message);
}
