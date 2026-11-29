package org.example.agentpractice.tools;

import dev.langchain4j.service.UserMessage;

public interface ToolsAssistant {

    String chat(@UserMessage String message);
}