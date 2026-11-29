package org.example.agentpractice.delegate;
import org.example.agentpractice.dto.ToolsChatResponse;
import org.example.agentpractice.service.ToolsChatService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ToolsChatDelegate {
    @Autowired
    private ToolsChatService toolsChatService;

    public ToolsChatResponse chat(String message) {
        ToolsChatResponse response = new ToolsChatResponse();
        response.setAnswer(toolsChatService.chat(message));
        return response;
    }
}
