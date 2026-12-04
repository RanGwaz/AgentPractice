package org.example.agentpractice.service;

import java.util.List;
import java.util.Map;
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
        if (param == null || param.getSceneDescription() == null || param.getSceneDescription().isBlank() || param.getMetricRequirements() == null || param.getMetricRequirements().isBlank()) {
            throw new IllegalArgumentException("场景描述和指标需求不能为空");
        }
        validateLength(param.getSceneDescription(), 10000);
        validateLength(param.getMetricRequirements(), 5000);
        validateLength(param.getDataDictionary(), 10000);
        EventDesignDto design = aiJsonParser.parse(promptedLlmService.generate("event-design.txt", param), EventDesignDto.class);
        design = BeanConverter.toSanitizedEventDesign(design);
        Map<String, String> fields = BeanConverter.toEventDesignFields(design);
        List<String> missingFields = fields.entrySet().stream().filter(entry -> entry.getValue() == null || entry.getValue().isBlank()).map(Map.Entry::getKey).toList();
        return BeanConverter.toEventDesignVo(design, missingFields);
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
