package org.example.agentpractice.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.service.AiServices;
import org.example.agentpractice.tools.CalculatorTools;
import org.example.agentpractice.tools.ToolsAssistant;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
public class LangChain4jConfig {

    @Bean
    ChatModel deepSeekChatModel(ObjectMapper objectMapper) throws IOException {
        Path configPath = Path.of("config.json");
        if (!Files.isRegularFile(configPath)) {
            throw new IllegalStateException("config.json was not found in the project working directory");
        }

        JsonNode config = objectMapper.readTree(configPath.toFile());
        String apiKey = config.path("DeepSeekApiKey").asText();
        if (apiKey.isBlank()) {
            throw new IllegalStateException("DeepSeekApiKey is missing from config.json");
        }

        return OpenAiChatModel.builder()
                .apiKey(apiKey)
                .baseUrl("https://api.deepseek.com")
                .modelName("deepseek-flash")
                .build();
    }

    @Bean
    ToolsAssistant toolsAssistant(ChatModel deepSeekChatModel, CalculatorTools calculatorTools) {
        return AiServices.builder(ToolsAssistant.class)
                .chatModel(deepSeekChatModel)
                .tools(calculatorTools)
                .build();
    }
}