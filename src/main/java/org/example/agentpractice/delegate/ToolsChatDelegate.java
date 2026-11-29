package org.example.agentpractice.delegate;

import org.example.agentpractice.dto.ToolsChatResponse;
import org.example.agentpractice.service.ToolsChatService;
import org.springframework.stereotype.Component;

@Component
public class ToolsChatDelegate {

    private final ToolsChatService toolsChatService;

    public ToolsChatDelegate(ToolsChatService toolsChatService) {
        this.toolsChatService = toolsChatService;
    }

    public ToolsChatResponse chat(String message) {
        return new ToolsChatResponse(toolsChatService.chat(message));
    }
}