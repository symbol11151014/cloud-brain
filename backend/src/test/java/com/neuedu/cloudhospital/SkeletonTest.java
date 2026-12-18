package com.neuedu.cloudhospital;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Path;
import com.neuedu.cloudhospital.shared.dto.PrescriptionDTO;
import com.neuedu.cloudhospital.shared.dto.ClinicalInfoDTO;
import com.neuedu.cloudhospital.ai.client.AiClient;
import com.neuedu.cloudhospital.common.result.ApiResponse;
import com.neuedu.cloudhospital.shared.dto.PrescriptionItemDTO;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "hospital.ai.mode=mock")
@ActiveProfiles("dev")
class SkeletonTest {
    @Autowired AiClient ai;
    @Autowired ObjectMapper mapper;

    @Test
    void startsWithoutMysqlOrKeys() {
        assertThat(ai.chat("test")).contains("离线示例");
    }

    @Test
    void readsNestedApifoxExamples() throws Exception {
        var paths = mapper.readTree(Path.of("../docs/apifox/cloud-hospital.openapi.json").toFile()).get("paths");
        JsonNode drugPlan = paths.get("/prescriptions/{id}/confirm")
                .at("/post/responses/200/content/application~1json/example/data");
        var dto = mapper.treeToValue(drugPlan, PrescriptionDTO.class);
        assertThat(dto.items()).isNotEmpty();
        assertThat(dto.confirmedAt()).isNotNull();
        assertThat(mapper.valueToTree(dto).get("items")).isEqualTo(drugPlan.get("items"));
        JsonNode clinical = paths.get("/prescriptions/diagnosis-suggestions")
                .at("/post/requestBody/content/application~1json/example");
        assertThat(mapper.treeToValue(clinical, ClinicalInfoDTO.class).vitalSigns()).isNotEmpty();
    }

    @Test
    void keepsIdAndDecimalPrecisionAndErrorData() throws Exception {
        var item = new PrescriptionItemDTO(Long.MAX_VALUE, "模拟药物", "测试", "测试",
                "测试", "测试", new BigDecimal("2.00"), "片");
        var json = mapper.readTree(mapper.writeValueAsString(item));
        assertThat(json.get("drugId").isTextual()).isTrue();
        assertThat(json.get("drugId").asText()).isEqualTo("9223372036854775807");
        assertThat(json.get("quantity").textValue()).isEqualTo("2.00");
        var error = new ApiResponse<>(10001, "请求参数错误", null, "demo");
        assertThat(mapper.writeValueAsString(error)).contains("\"data\":null");
    }
}
