package org.example.agentpractice.service;

import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import org.example.agentpractice.dto.EventDesignDto;
import org.example.agentpractice.dto.EventFieldDto;
import org.example.agentpractice.dto.EventDesignParam;
import org.example.agentpractice.dto.EventDesignVo;
import org.example.agentpractice.converter.BeanConverter;
import org.example.agentpractice.repository.EventSchemaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class EventDesignService {
    @Autowired
    private PromptedLlmService promptedLlmService;
    @Autowired
    private AiJsonParser aiJsonParser;
    @Autowired
    private EventSchemaRepository eventSchemaRepository;

    /**
     * 生成点位设计，并校验十个必需字段是否齐全。
     *
     * @param param 场景、指标需求和可选数据字典
     * @return 点位设计及字段完整度
     */
    public EventDesignVo design(EventDesignParam param) {
        validate(param);
        EventDesignVo result = toEventDesignVo(promptedLlmService.generate("event-design.txt", param));
        if (result.isComplete()) {
            eventSchemaRepository.save(result.getEventDesign());
        }
        return result;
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
                EventDesignVo result = toEventDesignVo(responseText);
                if (result.isComplete()) {
                    eventSchemaRepository.save(result.getEventDesign());
                }
                onComplete.accept(result);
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
        if (!hasValidSchema(design.getEventFields())) {
            missingFields = new ArrayList<>(missingFields);
            missingFields.add("eventFields（至少10个有效字段）");
        }
        return BeanConverter.toEventDesignVo(design, missingFields);
    }
    /**
     * 检查模型输出的字段定义是否达到数量、命名和类型要求。
     *
     * @param eventFields 结构化事件字段
     * @return 满足阶段三校验条件时返回 true
     */
    private boolean hasValidSchema(List<EventFieldDto> eventFields) {
        if (eventFields == null || eventFields.size() < 10) {
            return false;
        }
        Set<String> uniqueFields = new HashSet<>();
        for (EventFieldDto field : eventFields) {
            if (field == null || field.getFieldName() == null || !field.getFieldName().matches("[A-Za-z][A-Za-z0-9_]{0,127}")) {
                return false;
            }
            String fieldType = field.getFieldType();
            if (fieldType == null || !List.of("string", "number", "boolean", "timestamp", "json").contains(fieldType)) {
                return false;
            }
            if (!isCompatibleDatabaseType(field.getFieldType(), field.getDatabaseType())) {
                return false;
            }
            if ("ROOT".equals(field.getFieldLocation()) && !List.of("logId", "eventName", "eventTime").contains(field.getFieldName())) {
                return false;
            }
            if (!uniqueFields.add(field.getFieldLocation() + ":" + field.getFieldName())) {
                return false;
            }
        }
        return true;
    }
    /**
     * 检查字段校验类型和建议数据库类型是否相容。
     *
     * @param fieldType 字段运行时校验类型
     * @param databaseType 建议数据库类型
     * @return 类型相容时返回 true
     */
    private boolean isCompatibleDatabaseType(String fieldType, String databaseType) {
        return switch (fieldType) {
            case "string" -> "VARCHAR".equals(databaseType);
            case "number" -> List.of("INTEGER", "DECIMAL").contains(databaseType);
            case "boolean" -> "BOOLEAN".equals(databaseType);
            case "timestamp" -> "TIMESTAMP".equals(databaseType);
            case "json" -> "JSON".equals(databaseType);
            default -> false;
        };
    }
    /**
     * 校验点位设计请求的必填文本。
     *
     * @param param 点位设计请求
     */
    private void validate(EventDesignParam param) {
        if (param == null || param.getSceneDescription() == null || param.getSceneDescription().isBlank() || param.getMetricRequirements() == null || param.getMetricRequirements().isBlank()) {
            throw new IllegalArgumentException("场景描述和指标需求不能为空");
        }
    }
}
