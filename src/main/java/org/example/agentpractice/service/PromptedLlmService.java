package org.example.agentpractice.service;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.response.ChatResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.example.agentpractice.config.DeepSeekChatModelProvider;
import org.example.agentpractice.util.SensitiveDataMasker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class PromptedLlmService {
    @Autowired
    private DeepSeekChatModelProvider chatModelProvider;
    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 读取外置系统提示词，先脱敏输入，再调用模型。
     *
     * @param promptFileName resources/prompts 下的提示词文件名
     * @param input 提交给模型的业务输入
     * @return 模型返回的文本
     */
    public String generate(String promptFileName, Object input) {
        try (InputStream promptStream = new ClassPathResource("prompts/" + promptFileName).getInputStream()) {
            String systemPrompt = new String(promptStream.readAllBytes(), StandardCharsets.UTF_8);
            Map<String, Object> inputMap = objectMapper.convertValue(input, new TypeReference<Map<String, Object>>() { });
            Map<String, Object> safeInput = SensitiveDataMasker.maskProperties(inputMap);
            String maskedInput = SensitiveDataMasker.maskText(objectMapper.writeValueAsString(safeInput));
            ChatResponse response = chatModelProvider.getChatModel().chat(SystemMessage.from(systemPrompt), UserMessage.from(maskedInput));
            return response.aiMessage().text();
        } catch (IOException exception) {
            throw new IllegalStateException("请求处理失败");
        } catch (RuntimeException exception) {
            throw new IllegalStateException("模型处理失败");
        }
    }
}
