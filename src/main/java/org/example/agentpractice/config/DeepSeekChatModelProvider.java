package org.example.agentpractice.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import jakarta.annotation.PostConstruct;
import java.time.Duration;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class DeepSeekChatModelProvider {
    // 读取本地配置文件的 JSON 工具。
    @Autowired
    private ObjectMapper objectMapper;
    // 当前配置的 LangChain4j 聊天模型。
    @Getter
    private ChatModel chatModel;
    // 当前配置的 LangChain4j 流式聊天模型。
    @Getter
    private StreamingChatModel streamingChatModel;

    /**
     * 读取本地密钥并初始化模型客户端。
     *
     * @throws IOException 配置文件无法读取时抛出
     */
    @PostConstruct
    public void initialize() throws IOException {
        Path configPath = Path.of("config.json");
        if (!Files.isRegularFile(configPath)) {
            throw new IllegalStateException("config.json was not found in the project working directory");
        }
        JsonNode config = objectMapper.readTree(configPath.toFile());
        String apiKey = config.path("DeepSeekApiKey").asText();
        if (apiKey.isBlank()) {
            throw new IllegalStateException("DeepSeekApiKey is missing from config.json");
        }
        chatModel = OpenAiChatModel.builder().apiKey(apiKey).baseUrl("https://api.deepseek.com").modelName("deepseek-flash").timeout(Duration.ofSeconds(570)).logRequests(false).logResponses(false).build();
        streamingChatModel = OpenAiStreamingChatModel.builder().apiKey(apiKey).baseUrl("https://api.deepseek.com").modelName("deepseek-flash").timeout(Duration.ofSeconds(570)).logRequests(false).logResponses(false).build();
    }
}
