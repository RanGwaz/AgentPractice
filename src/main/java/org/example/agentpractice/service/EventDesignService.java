package org.example.agentpractice.service;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.example.agentpractice.dto.EventDesignDto;
import org.example.agentpractice.dto.EventDesignParam;
import org.example.agentpractice.dto.EventDesignVo;
import org.example.agentpractice.converter.BeanConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class EventDesignService {
    @Autowired
    private PromptedLlmService promptedLlmService;
    @Autowired
    private AiJsonParser aiJsonParser;

    /**
     * 生成点位设计，并校验十个必需字段是否齐全。
     *
     * @param param 场景、指标需求和可选数据字典
     * @return 点位设计及字段完整度
     */
    public EventDesignVo design(EventDesignParam param) {
        validate(param);
        return toEventDesignVo(promptedLlmService.generate("event-design.txt", param));
    }
    /**
     * 流式生成点位设计，并在模型完成后执行字段完整度校验。
     *
     * @param param 场景、指标需求和可选数据字典
     * @param onToken 模型生成片段回调
     * @param onComplete 点位设计完成回调
     * @param onError 安全错误回调
     */
    public void designStream(EventDesignParam param, Consumer<String> onToken, Consumer<EventDesignVo> onComplete, Consumer<RuntimeException> onError) {
        validate(param);
        promptedLlmService.generateStream("event-design.txt", param, onToken, responseText -> {
            try {
                onComplete.accept(toEventDesignVo(responseText));
            } catch (RuntimeException exception) {
                onError.accept(new IllegalStateException("模型返回格式无法识别"));
            }
        }, onError);
    }
    /**
     * 将模型响应转换为点位设计并计算必填字段完整度。
     *
     * @param responseText 模型返回文本
     * @return 点位设计及字段完整度
     */
    private EventDesignVo toEventDesignVo(String responseText) {
        EventDesignDto design = aiJsonParser.parse(responseText, EventDesignDto.class);
        design = BeanConverter.toEventDesign(design);
        Map<String, String> fields = BeanConverter.toEventDesignFields(design);
        List<String> missingFields = fields.entrySet().stream().filter(entry -> entry.getValue() == null || entry.getValue().isBlank()).map(Map.Entry::getKey).toList();
        return BeanConverter.toEventDesignVo(design, missingFields);
    }
    /**
     * 校验点位设计请求及文本长度。
     *
     * @param param 点位设计请求
     */
    private void validate(EventDesignParam param) {
        if (param == null || param.getSceneDescription() == null || param.getSceneDescription().isBlank() || param.getMetricRequirements() == null || param.getMetricRequirements().isBlank()) {
            throw new IllegalArgumentException("场景描述和指标需求不能为空");
        }
        validateLength(param.getSceneDescription(), 10000);
        validateLength(param.getMetricRequirements(), 5000);
        validateLength(param.getDataDictionary(), 10000);
    }
    /**
     * 校验文本长度上限。
     *
     * @param value 待校验文本
     * @param maxLength 最大字符数
     */
    private void validateLength(String value, int maxLength) {
        if (value != null && value.length() > maxLength) {
            throw new IllegalArgumentException("输入内容超出长度限制");
        }
    }
}
