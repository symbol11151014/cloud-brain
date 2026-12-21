package com.neuedu.cloudhospital.modules.record;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.cloudhospital.modules.record.ai.tool.RecordAI;
import com.neuedu.cloudhospital.modules.record.dto.RecordModels.*;
import com.neuedu.cloudhospital.modules.record.service.RecordFailure;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.*;

class RecordAITest {
    private final ObjectMapper json = new ObjectMapper();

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
