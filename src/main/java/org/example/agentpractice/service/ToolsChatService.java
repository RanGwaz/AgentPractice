package org.example.agentpractice.service;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.PostConstruct;
import org.example.agentpractice.config.DeepSeekChatModelProvider;
import org.example.agentpractice.tools.CalculatorTools;
import org.example.agentpractice.tools.ToolsAssistant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
@Service
public class ToolsChatService {
    @Autowired
    private DeepSeekChatModelProvider chatModelProvider;
    @Autowired
    private CalculatorTools calculatorTools;
    private ToolsAssistant assistant;

    @PostConstruct
    public void initialize() {
        assistant = AiServices.builder(ToolsAssistant.class).chatModel(chatModelProvider.getChatModel()).tools(calculatorTools).build();
    }
    public String chat(String message) {
        return assistant.chat(message);
    }
}