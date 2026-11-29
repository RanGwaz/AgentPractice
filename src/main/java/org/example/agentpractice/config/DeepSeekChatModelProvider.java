package org.example.agentpractice.config;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import jakarta.annotation.PostConstruct;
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
    @Autowired
    private ObjectMapper objectMapper;
    @Getter
    private ChatModel chatModel;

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
        chatModel = OpenAiChatModel.builder().apiKey(apiKey).baseUrl("https://api.deepseek.com").modelName("deepseek-flash").logRequests(true).logResponses(true).build();
    }
}
