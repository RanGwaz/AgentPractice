package org.example.agentpractice.service;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.example.agentpractice.converter.BeanConverter;
import org.example.agentpractice.dto.EventFieldDto;
import org.example.agentpractice.dto.EventLogIngestParam;
import org.example.agentpractice.dto.EventLogIngestVo;
import org.example.agentpractice.dto.EventLogParam;
import org.example.agentpractice.dto.EventLogResultVo;
import org.example.agentpractice.repository.EventLogRepository;
import org.example.agentpractice.repository.EventSchemaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class EventIngestionService {
    @Autowired
    private EventLogRepository eventLogRepository;
    @Autowired
    private EventSchemaRepository eventSchemaRepository;
    @Autowired
    private ObjectMapper objectMapper;
    // 单批允许接收的最大日志数。
    @Value("${tracking.ingest.max-batch-size:1000}")
    private int maxBatchSize;

    /**
     * 按阶段一登记的动态 Schema 校验日志，脱敏、幂等去重并批量保存。
     *
     * @param param 待处理的日志批次
     * @return 批次统计和逐条处理状态
     */
    public EventLogIngestVo ingest(EventLogIngestParam param) {
        long startedAt = System.nanoTime();
        if (param == null || param.getEventLogs() == null) {
            throw new IllegalArgumentException("事件日志列表不能为空");
        }
        if (param.getEventLogs().size() > maxBatchSize) {
            throw new IllegalArgumentException("单批日志数量超出配置上限");
        }
        List<EventLogResultVo> itemResults = new ArrayList<>();
        List<EventLogParam> validLogs = new ArrayList<>();
        Map<String, Integer> validResultIndexes = new LinkedHashMap<>();
        Map<String, List<EventFieldDto>> schemaCache = new HashMap<>();
        Set<String> seenIds = new HashSet<>();
        Set<String> validIds = new LinkedHashSet<>();
        int duplicateCount = 0;
        int rejectedCount = 0;
        for (EventLogParam sourceLog : param.getEventLogs()) {
            EventLogParam eventLog = BeanConverter.toSanitizedEventLog(sourceLog);
            List<EventFieldDto> schema = eventLog == null ? List.of() : schemaFor(eventLog.getEventName(), schemaCache);
            String validationError = validate(eventLog, schema);
            int resultIndex = itemResults.size();
            String logId = eventLog == null || eventLog.getLogId() == null ? "未知" : eventLog.getLogId();
            if (validationError != null) {
                itemResults.add(BeanConverter.toEventLogResultVo(logId, "格式错误", validationError));
                rejectedCount++;
                continue;
            }
            validIds.add(eventLog.getLogId());
            itemResults.add(BeanConverter.toEventLogResultVo(eventLog.getLogId(), "待入库", "日志格式有效"));
            if (!seenIds.add(eventLog.getLogId())) {
                itemResults.set(resultIndex, BeanConverter.toEventLogResultVo(eventLog.getLogId(), "已去重", "本批次存在相同 logId"));
                duplicateCount++;
            } else {
                validLogs.add(eventLog);
                validResultIndexes.put(eventLog.getLogId(), resultIndex);
            }
        }
        Set<String> existingIds = eventLogRepository.findExistingIds(validLogs.stream().map(EventLogParam::getLogId).toList());
        List<EventLogParam> logsToSave = new ArrayList<>();
        for (EventLogParam eventLog : validLogs) {
            int resultIndex = validResultIndexes.get(eventLog.getLogId());
            if (existingIds.contains(eventLog.getLogId())) {
                itemResults.set(resultIndex, BeanConverter.toEventLogResultVo(eventLog.getLogId(), "已去重", "logId 已存在"));
                duplicateCount++;
            } else {
                logsToSave.add(eventLog);
            }
        }
        Set<String> insertedIds = eventLogRepository.saveBatch(logsToSave);
        for (EventLogParam eventLog : logsToSave) {
            int resultIndex = validResultIndexes.get(eventLog.getLogId());
            if (insertedIds.contains(eventLog.getLogId())) {
                itemResults.set(resultIndex, BeanConverter.toEventLogResultVo(eventLog.getLogId(), "入库成功", "日志已校验、脱敏并保存"));
            } else {
                itemResults.set(resultIndex, BeanConverter.toEventLogResultVo(eventLog.getLogId(), "已去重", "并发请求已写入相同 logId"));
                duplicateCount++;
            }
        }
        long processingTimeMs = (System.nanoTime() - startedAt) / 1_000_000;
        double averageLatencyMs = processingTimeMs;
        return BeanConverter.toEventLogIngestVo(param.getEventLogs().size(), insertedIds.size(), duplicateCount, rejectedCount, new ArrayList<>(validIds), processingTimeMs, averageLatencyMs, itemResults);
    }

    /**
     * 从批内缓存读取事件字段 Schema。
     *
     * @param eventCode 稳定的事件编码
     * @param schemaCache 当前批次的 Schema 缓存
     * @return 事件字段定义
     */
    private List<EventFieldDto> schemaFor(String eventCode, Map<String, List<EventFieldDto>> schemaCache) {
        if (eventCode == null || eventCode.isBlank()) {
            return List.of();
        }
        if (!schemaCache.containsKey(eventCode)) {
            schemaCache.put(eventCode, eventSchemaRepository.findFields(eventCode));
        }
        return schemaCache.get(eventCode);
    }

    /**
     * 校验日志基础结构、ISO 时间、动态字段必填项和字段类型。
     *
     * @param eventLog 已脱敏的日志
     * @param schema 阶段一保存的事件 Schema
     * @return 校验失败原因；通过时返回 null
     */
    private String validate(EventLogParam eventLog, List<EventFieldDto> schema) {
        if (eventLog == null) {
            return "日志内容不能为空";
        }
        String logId = eventLog.getLogId();
        String eventName = eventLog.getEventName();
        if (logId == null || logId.isBlank() || logId.length() > 128) {
            return "缺少有效的 logId";
        }
        if (eventName == null || eventName.isBlank() || eventName.length() > 256) {
            return "缺少有效的 eventName";
        }
        if (schema == null || schema.isEmpty()) {
            return "未找到阶段一登记的事件 Schema";
        }
        if (eventLog.getEventTime() == null || eventLog.getEventTime().isBlank()) {
            return "缺少必填字段 eventTime";
        }
        try {
            OffsetDateTime.parse(eventLog.getEventTime());
        } catch (DateTimeParseException exception) {
            return "字段 eventTime 必须为带时区的 ISO-8601 时间";
        }
        Map<String, EventFieldDto> propertyFields = new HashMap<>();
        for (EventFieldDto field : schema) {
            if ("PROPERTIES".equals(field.getFieldLocation())) {
                propertyFields.put(field.getFieldName(), field);
            }
            Object value = fieldValue(eventLog, field);
            if (field.isRequired() && isMissing(value)) {
                return "缺少必填字段 " + field.getFieldName();
            }
            if (value != null && !matchesType(value, field.getFieldType())) {
                return "字段 " + field.getFieldName() + " 类型错误，应为 " + field.getFieldType();
            }
        }
        for (String propertyName : eventLog.getProperties().keySet()) {
            if (!propertyFields.containsKey(propertyName)) {
                return "存在 Schema 未定义的字段 " + propertyName;
            }
        }
        if (objectMapper.writeValueAsBytes(eventLog.getProperties()).length > 16384) {
            return "事件属性超过单条日志存储上限";
        }
        return null;
    }

    /**
     * 根据字段位置读取日志根字段或 properties 中的值。
     *
     * @param eventLog 当前事件日志
     * @param field 字段 Schema
     * @return 字段值；字段不存在时返回 null
     */
    private Object fieldValue(EventLogParam eventLog, EventFieldDto field) {
        if ("PROPERTIES".equals(field.getFieldLocation())) {
            return eventLog.getProperties().get(field.getFieldName());
        }
        return switch (field.getFieldName()) {
            case "logId" -> eventLog.getLogId();
            case "eventName" -> eventLog.getEventName();
            case "eventTime" -> eventLog.getEventTime();
            default -> null;
        };
    }

    /**
     * 判断动态字段是否符合设计类型。
     *
     * @param value 日志中的字段值
     * @param fieldType Schema 中的字段类型
     * @return 类型匹配时返回 true
     */
    private boolean matchesType(Object value, String fieldType) {
        return switch (fieldType) {
            case "string" -> value instanceof String;
            case "number" -> value instanceof Number && isFiniteNumber((Number) value);
            case "boolean" -> value instanceof Boolean;
            case "timestamp" -> value instanceof String && isOffsetTimestamp((String) value);
            case "json" -> value instanceof Map<?, ?> || value instanceof List<?>;
            default -> false;
        };
    }

    /**
     * 检查数字是否可以安全转换为十进制数。
     *
     * @param value 待检查数字
     * @return 可转换时返回 true
     */
    private boolean isFiniteNumber(Number value) {
        try {
            new BigDecimal(value.toString());
            return true;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    /**
     * 检查时间字段是否为带时区的 ISO-8601 格式。
     *
     * @param value 时间文本
     * @return 格式有效时返回 true
     */
    private boolean isOffsetTimestamp(String value) {
        try {
            OffsetDateTime.parse(value);
            return true;
        } catch (DateTimeParseException exception) {
            return false;
        }
    }

    /**
     * 判断必填字段是否未提供。
     *
     * @param value 字段值
     * @return 缺失或空白时返回 true
     */
    private boolean isMissing(Object value) {
        return value == null || value instanceof String string && string.isBlank();
    }
}
