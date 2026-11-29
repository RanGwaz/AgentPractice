package org.example.agentpractice.service;

import org.example.agentpractice.tools.ToolsAssistant;
import org.springframework.stereotype.Service;

@Service
public class ToolsChatService {

    private final ToolsAssistant assistant;

    public ToolsChatService(ToolsAssistant assistant) {
        this.assistant = assistant;
    }

    public String chat(String message) {
        return assistant.chat(message);
    }
}