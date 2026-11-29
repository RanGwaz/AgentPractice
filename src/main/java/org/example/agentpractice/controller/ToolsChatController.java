package org.example.agentpractice.controller;

import org.example.agentpractice.delegate.ToolsChatDelegate;
import org.example.agentpractice.dto.ToolsChatRequest;
import org.example.agentpractice.dto.ToolsChatResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tools/chat")
public class ToolsChatController {

    private final ToolsChatDelegate toolsChatDelegate;

    public ToolsChatController(ToolsChatDelegate toolsChatDelegate) {
        this.toolsChatDelegate = toolsChatDelegate;
    }

    @PostMapping
    public ToolsChatResponse chat(@RequestBody ToolsChatRequest request) {
        return toolsChatDelegate.chat(request.message());
    }
}