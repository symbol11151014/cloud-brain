package com.neuedu.cloudhospital.modules.prescription.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModelResponseParserTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void acceptsJsonArrayInsideMarkdownFence() throws Exception {
        var result = ModelResponseParser.parseArray("```json\n[{\"decision\":\"PASS\"}]\n```", json);

        assertTrue(result.isArray());
        assertEquals("PASS", result.get(0).path("decision").asText());
    }

    @Test
    void acceptsArraySurroundedByShortExplanatoryText() throws Exception {
        var result = ModelResponseParser.parseArray("结果如下\n[{\"text\":\"方括号 [ ] 在字符串中\",\"items\":[1,2]}]\n完成", json);

        assertEquals(1, result.size());
        assertEquals(2, result.get(0).path("items").size());
    }

    @Test
    void rejectsTextWithoutJsonArray() {
        assertThrows(IllegalArgumentException.class,
                () -> ModelResponseParser.parseArray("暂时无法判断", json));
    }
}
