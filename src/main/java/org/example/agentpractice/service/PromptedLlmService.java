package org.example.agentpractice.service;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.example.agentpractice.config.DeepSeekChatModelProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
@Slf4j
public class PromptedLlmService {
    @Autowired
    private DeepSeekChatModelProvider chatModelProvider;
    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 读取外置系统提示词并调用模型，日志只记录请求和响应长度。
     *
     * @param promptFileName resources/prompts 下的提示词文件名
     * @param input 提交给模型的业务输入
     * @return 模型返回的文本
     */
    public String generate(String promptFileName, Object input) {
        String systemPrompt = readPrompt(promptFileName);
        String inputText = toInputText(input);
        try {
            log.debug("调用模型 prompt={} inputLength={}", promptFileName, inputText.length());
            ChatResponse response = chatModelProvider.getChatModel().chat(SystemMessage.from(systemPrompt), UserMessage.from(inputText));
            String responseText = response.aiMessage().text();
            log.debug("模型响应 prompt={} responseLength={}", promptFileName, responseText.length());
            return responseText;
        } catch (RuntimeException exception) {
            throw new IllegalStateException("模型处理失败");
        }
    }
    /**
     * 以流式方式调用模型并逐段返回生成内容。
     *
     * @param promptFileName resources/prompts 下的提示词文件名
     * @param input 提交给模型的业务输入
     * @param onToken 模型生成片段回调
     * @param onComplete 模型完整响应回调
     * @param onError 安全错误回调
     */
    public void generateStream(String promptFileName, Object input, Consumer<String> onToken, Consumer<String> onComplete, Consumer<RuntimeException> onError) {
        String systemPrompt = readPrompt(promptFileName);
        String inputText = toInputText(input);
        StringBuilder responseBuffer = new StringBuilder();
        log.debug("调用模型 prompt={} inputLength={}", promptFileName, inputText.length());
        try {
            chatModelProvider.getStreamingChatModel().chat(List.of(SystemMessage.from(systemPrompt), UserMessage.from(inputText)), new StreamingChatResponseHandler() {
                @Override
                public void onPartialResponse(String partialResponse) {
                    responseBuffer.append(partialResponse);
                    onToken.accept(partialResponse);
                }
                @Override
                public void onCompleteResponse(ChatResponse response) {
                    String responseText = response.aiMessage().text();
                    if (responseText == null || responseText.isBlank()) {
                        responseText = responseBuffer.toString();
                    }
                    log.debug("模型流式响应 prompt={} responseLength={}", promptFileName, responseText.length());
                    onComplete.accept(responseText);
                }
                @Override
                public void onError(Throwable error) {
                    log.warn("模型流式调用失败 prompt={}", promptFileName);
                    onError.accept(new IllegalStateException("模型处理失败"));
                }
            });
        } catch (RuntimeException exception) {
            log.warn("模型流式调用失败 prompt={}", promptFileName);
            onError.accept(new IllegalStateException("模型处理失败"));
        }
    }
    /**
     * 读取外置系统提示词。
     *
     * @param promptFileName resources/prompts 下的提示词文件名
     * @return 系统提示词文本
     */
    private String readPrompt(String promptFileName) {
        try (InputStream promptStream = new ClassPathResource("prompts/" + promptFileName).getInputStream()) {
            return new String(promptStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("请求处理失败");
        }
    }
    /**
     * 将业务输入序列化为模型请求文本。
     *
     * @param input 提交给模型的业务输入
     * @return JSON 格式的模型输入
     */
    private String toInputText(Object input) {
        try {
            Map<String, Object> inputMap = objectMapper.convertValue(input, new TypeReference<Map<String, Object>>() { });
            return objectMapper.writeValueAsString(inputMap);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("请求处理失败");
        }
    }
}
