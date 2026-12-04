package org.example.agentpractice.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class AiJsonParser {
    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 将模型返回的 JSON 文本转换为指定 DTO。
     *
     * @param response 模型返回文本
     * @param targetType 目标 DTO 类型
     * @param <T> 目标类型
     * @return 转换后的 DTO
     */
    public <T> T parse(String response, Class<T> targetType) {
        if (response == null || response.isBlank()) {
            throw new IllegalStateException("模型未返回内容");
        }
        String json = response.trim().replaceFirst("(?s)^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "");
        try {
            return objectMapper.readValue(json, targetType);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("模型返回格式无法识别");
        }
    }
}
