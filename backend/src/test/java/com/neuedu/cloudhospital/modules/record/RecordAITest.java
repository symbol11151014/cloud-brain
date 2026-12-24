package com.neuedu.cloudhospital.modules.record;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.modules.record.ai.tool.RecordAI;
import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.modules.record.service.RecordFailure;
import com.neuedu.cloudhospital.shared.dto.*;
import com.neuedu.cloudhospital.shared.enums.RecordStatus;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.*;

/** 在本机模拟模型响应，验证文本与工具调用的边界，运行时无需真实模型密钥。 */
class RecordAITest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void independentModeDoesNotSendRequestsWithoutExplicitConfiguration() {
        var offline=new RecordAI(json,"mock","","","");
        assertThat(offline.plan(new WorkflowRequest(601L,"复诊",null))).contains("历史病历");
        assertThatIllegalArgumentException().isThrownBy(() ->
                new RecordAI(json,"deepseek","https://api.deepseek.com","","example")).withMessageContaining("RECORD_AI_API_KEY");
        assertThatIllegalArgumentException().isThrownBy(() ->
                new RecordAI(json,"invalid","https://example.com","demo","example"));
    }

    /** 用本机 HTTP 服务核对实际发出的请求，不调用外部模型，也不需要真实密钥。 */
    @Test
    void deepSeekTextAndArchiveUseTheSamePrivateSettings() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var requests=new java.util.concurrent.CopyOnWriteArrayList<com.fasterxml.jackson.databind.JsonNode>();
        server.createContext("/chat/completions", exchange -> {
            try (exchange) {
                var payload=json.readTree(exchange.getRequestBody());
                requests.add(payload);
                boolean tool=payload.hasNonNull("tools") && !payload.get("tools").isEmpty();
                var args=json.writeValueAsString(new RecordAI.ArchiveArgs("11",3));
                var call=Map.of("id","call_demo","type","function","function",Map.of(
                        "name","archiveMedicalRecord","arguments",args));
                var message=tool ? Map.of("role","assistant","content","","tool_calls",List.of(call))
                        : Map.of("role","assistant","content","FOLLOW_UP");
                var choice=Map.of("index",0,"finish_reason",tool?"tool_calls":"stop","message",message);
                byte[] body=json.writeValueAsBytes(Map.of("id","demo","object","chat.completion",
                        "model","private-model","created",1,"choices",List.of(choice)));
                exchange.getResponseHeaders().set("Content-Type","application/json");
                boolean valid="Bearer demo-only".equals(exchange.getRequestHeaders().getFirst("Authorization"));
                exchange.sendResponseHeaders(valid?200:401,body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            var ai=new RecordAI(json,"deepseek","http://127.0.0.1:"+server.getAddress().getPort()+"/","demo-only","private-model");
            assertThat(ai.plan(new WorkflowRequest(601L,"演示",null))).contains("历史病历");
            var snapshot=new RecordResult(null,null,List.of(),List.of(),"虚构资料");
            assertThat(ai.archive(11,3,()->snapshot)).isSameAs(snapshot);
            assertThat(requests).hasSize(2).allSatisfy(body -> {
                assertThat(body.path("model").asText()).isEqualTo("private-model");
                assertThat(body.at("/thinking/type").asText()).isEqualTo("disabled");
                assertThat(body.toString()).doesNotContain("demo-only","虚构资料");
            });
            assertThat(requests.get(1).path("tool_choice").asText()).isEqualTo("required");
            assertThat(requests.get(1).at("/tools/0/function/name").asText()).isEqualTo("archiveMedicalRecord");
        } finally { server.stop(0); }
    }

    /** 核对模型输入没有拼入各类业务编号，并确保质检意见不会覆盖原始资料。 */
    @Test
    void reviewAndDigestKeepSourceAndModelAdviceSeparate() {
        var summary=new MedicalRecordSummaryDTO(32101L,32102L,32103L,32104L,RecordStatus.ARCHIVED,2,
                java.time.OffsetDateTime.parse("2026-01-01T08:00:00+08:00"));
        var info=new ClinicalInfoDTO(32102L,"模拟主诉","否认过敏史",null,null,null);
        var record=new RecordResult(summary,info,List.of(),List.of(),"演示意见");
        var profile=new HealthProfileDTO(32103L,null,List.of("模拟过敏原"),List.of());
        var ai=new RecordAI(message -> {
            assertThat(message).contains("模拟主诉").doesNotContain("32101","32102","32103","32104");
            if (message.contains("文书质检")) {
                assertThat(message).contains("模拟过敏原");
                return "请核对过敏史";
            }
            assertThat(message).contains("[1]").doesNotContain("模拟过敏原");
            return "[1] 模拟摘要";
        },json,"openai","http://127.0.0.1","test","test");
        var review=ai.quality(record,profile,List.of());
        assertThat(review.mock()).isFalse();
        assertThat(review.findings()).anyMatch(s -> s.contains("否认过敏"));
        assertThat(review.advice()).isEqualTo("请核对过敏史");
        var digest=ai.digest(List.of(record));
        assertThat(digest.mock()).isFalse();
        assertThat(digest.summary()).isEqualTo("[1] 模拟摘要");
        assertThat(digest.sources()).containsExactly(summary);
    }

    /** 分别模拟连接故障和超时，检查前端收到的 HTTP 状态和业务码。 */
    @Test
    void onlineErrorsNeverGenerateMockRecords() {
        var ai = new RecordAI(message -> {
            if (message.contains("超时样例")) throw new RuntimeException(new SocketTimeoutException());
            throw new IllegalStateException();
        },json,"openai","http://127.0.0.1","test","test");
        var failure = catchThrowableOfType(RecordFailure.class, () -> ai.plan(new WorkflowRequest(601L,"复诊",null)));
        assertThat(failure.status).isEqualTo(502);
        assertThat(failure.code).isEqualTo(60002);
        var timeout = catchThrowableOfType(RecordFailure.class, () -> ai.extract(new ExtractionRequest(601L,"超时样例")));
        assertThat(timeout.status).isEqualTo(504);
        assertThat(timeout.code).isEqualTo(60004);
    }

    /** 本地服务先返回错误编号，再返回正确参数。只有第二次能触发实际的归档回调。 */
    @Test
    void onlyOneMatchingToolCallCanCommit() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var commits=new AtomicInteger();
        var requestCount=new AtomicInteger();
        server.createContext("/v1/chat/completions", exchange -> {
            try (exchange) {
                var request=json.readTree(exchange.getRequestBody());
                String tool=request.at("/tools/0/function/name").asText();
                String id=requestCount.incrementAndGet()==1?"999":"11";
                String args=json.writeValueAsString(new RecordAI.ArchiveArgs(id,3));
                var call=Map.of("id","call_test","type","function","function",Map.of("name",tool,"arguments",args));
                var message=Map.of("role","assistant","tool_calls",List.of(call));
                var choice=Map.of("index",0,"finish_reason","tool_calls","message",message);
                byte[] body=json.writeValueAsBytes(Map.of("id","demo","object","chat.completion","model","test",
                        "created",1,"choices",List.of(choice)));
                exchange.getResponseHeaders().set("Content-Type","application/json");
                exchange.sendResponseHeaders(200,body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            var ai=new RecordAI(m->"",json,"openai","http://127.0.0.1:"+server.getAddress().getPort(),"test","test");
            var snapshot=new RecordResult(null,null,List.of(),List.of(),"模拟测试");
            java.util.function.Supplier<RecordResult> commit=()->{ commits.incrementAndGet(); return snapshot; };
            assertThatThrownBy(()->ai.archive(11L,3,commit)).isInstanceOf(RecordFailure.class);
            assertThat(commits.get()).isZero();
            assertThat(ai.archive(11L,3,commit)).isSameAs(snapshot);
            assertThat(commits.get()).isOne();
        } finally {
            server.stop(0);
        }
    }
}
