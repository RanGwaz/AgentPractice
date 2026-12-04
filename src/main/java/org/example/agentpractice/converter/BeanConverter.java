package org.example.agentpractice.converter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Locale;
import org.example.agentpractice.dto.ApiErrorVo;
import org.example.agentpractice.dto.EventDesignDto;
import org.example.agentpractice.dto.EventFieldDto;
import org.example.agentpractice.dto.EventDesignVo;
import org.example.agentpractice.dto.EventLogIngestVo;
import org.example.agentpractice.dto.EventLogParam;
import org.example.agentpractice.dto.EventLogResultVo;
import org.example.agentpractice.dto.EventScriptTranslateParam;
import org.example.agentpractice.dto.EventScriptTranslationVo;
import org.example.agentpractice.dto.MetricCalculateParam;
import org.example.agentpractice.dto.MetricCalculateVo;
import org.example.agentpractice.dto.MetricCalculationPlanVo;
import org.example.agentpractice.dto.MetricFilterDto;
import org.example.agentpractice.dto.MetricPlanDto;
import org.example.agentpractice.dto.MetricResultVo;
import org.example.agentpractice.po.EventLogPo;
import org.example.agentpractice.po.EventSchemaPo;
import org.example.agentpractice.util.SensitiveDataMasker;
import tools.jackson.databind.ObjectMapper;

public class BeanConverter {
    /**
     * 复制点位设计字段，供接口层格式化展示。
     *
     * @param source 模型返回的点位设计
     * @return 点位设计副本
     */
    public static EventDesignDto toEventDesign(EventDesignDto source) {
        EventDesignDto target = new EventDesignDto();
        target.setEventCode(source.getEventCode());
        target.setEventName(source.getEventName());
        target.setBusinessPurpose(source.getBusinessPurpose());
        target.setTriggerCondition(source.getTriggerCondition());
        target.setTriggerTiming(source.getTriggerTiming());
        target.setReportingFrequency(source.getReportingFrequency());
        target.setReportingChannel(source.getReportingChannel());
        target.setEventParameters(source.getEventParameters());
        target.setEventFields(toEventFields(source.getEventFields()));
        target.setPrivacyRequirements(source.getPrivacyRequirements());
        target.setRelatedMetrics(source.getRelatedMetrics());
        return target;
    }
    /**
     * 将点位设计转成字段名与字段值映射，用于必填校验。
     *
     * @param design 点位设计
     * @return 字段名与字段值映射
     */
    public static Map<String, String> toEventDesignFields(EventDesignDto design) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("eventCode", design.getEventCode());
        fields.put("eventName", design.getEventName());
        fields.put("businessPurpose", design.getBusinessPurpose());
        fields.put("triggerCondition", design.getTriggerCondition());
        fields.put("triggerTiming", design.getTriggerTiming());
        fields.put("reportingFrequency", design.getReportingFrequency());
        fields.put("reportingChannel", design.getReportingChannel());
        fields.put("eventParameters", design.getEventParameters());
        fields.put("privacyRequirements", design.getPrivacyRequirements());
        fields.put("relatedMetrics", design.getRelatedMetrics());
        return fields;
    }
    /**
     * 创建点位设计接口响应。
     *
     * @param design 设计内容
     * @param missingFields 未填写字段
     * @return 点位设计校验结果
     */
    public static EventDesignVo toEventDesignVo(EventDesignDto design, List<String> missingFields) {
        EventDesignVo result = new EventDesignVo();
        result.setComplete(missingFields.isEmpty());
        result.setPresentFieldCount(10 - missingFields.size());
        result.setRequiredFieldCount(10);
        result.setMissingFields(missingFields);
        result.setEventDesign(design);
        return result;
    }
    /**
     * 复制并规范化事件字段定义，供入库校验和前端展示共用。
     *
     * @param source 模型生成的字段定义
     * @return 字段类型和位置已标准化的副本
     */
    public static List<EventFieldDto> toEventFields(List<EventFieldDto> source) {
        List<EventFieldDto> result = new ArrayList<>();
        if (source == null) {
            return result;
        }
        for (EventFieldDto sourceField : source) {
            if (sourceField == null) {
                continue;
            }
            EventFieldDto field = new EventFieldDto();
            field.setFieldName(sourceField.getFieldName());
            String fieldType = sourceField.getFieldType() == null ? "string" : sourceField.getFieldType().trim().toLowerCase(Locale.ROOT);
            if (List.of("varchar", "string", "text").contains(fieldType)) {
                fieldType = "string";
            } else if (List.of("integer", "int", "decimal", "number", "numeric", "float", "double").contains(fieldType)) {
                fieldType = "number";
            } else if (List.of("bool", "boolean").contains(fieldType)) {
                fieldType = "boolean";
            } else if (List.of("timestamp", "datetime", "date", "time").contains(fieldType)) {
                fieldType = "timestamp";
            } else if (List.of("json", "object", "array").contains(fieldType)) {
                fieldType = "json";
            }
            field.setFieldType(fieldType);
            String databaseType = sourceField.getDatabaseType();
            if (databaseType == null || databaseType.isBlank()) {
                databaseType = switch (fieldType) {
                    case "number" -> "DECIMAL";
                    case "boolean" -> "BOOLEAN";
                    case "timestamp" -> "TIMESTAMP";
                    case "json" -> "JSON";
                    default -> "VARCHAR";
                };
            }
            field.setDatabaseType(databaseType.toUpperCase(Locale.ROOT));
            field.setRequired(sourceField.isRequired());
            String fieldLocation = sourceField.getFieldLocation();
            field.setFieldLocation("ROOT".equalsIgnoreCase(fieldLocation) ? "ROOT" : "PROPERTIES");
            field.setBusinessMeaning(sourceField.getBusinessMeaning());
            field.setPrivacyRequirement(sourceField.getPrivacyRequirement());
            result.add(field);
        }
        return result;
    }
    /**
     * 将点位设计转换为数据库中的结构化 Schema 记录。
     *
     * @param design 完整的事件设计
     * @param objectMapper JSON 序列化工具
     * @return 可持久化的 Schema 对象
     */
    public static EventSchemaPo toEventSchemaPo(EventDesignDto design, ObjectMapper objectMapper) {
        EventSchemaPo result = new EventSchemaPo();
        result.setEventCode(design.getEventCode());
        result.setEventName(design.getEventName());
        try {
            result.setSchemaJson(objectMapper.writeValueAsString(toEventDesign(design)));
        } catch (RuntimeException exception) {
            throw new IllegalStateException("事件 Schema 保存失败");
        }
        return result;
    }
    /**
     * 将数据库中的 Schema JSON 还原为字段定义。
     *
     * @param schemaJson 数据库中的字段 Schema
     * @param objectMapper JSON 反序列化工具
     * @return 结构化事件字段
     */
    public static List<EventFieldDto> toEventFields(String schemaJson, ObjectMapper objectMapper) {
        try {
            EventDesignDto design = objectMapper.readValue(schemaJson, EventDesignDto.class);
            return toEventFields(design.getEventFields());
        } catch (RuntimeException exception) {
            throw new IllegalStateException("事件 Schema 无法读取");
        }
    }
    /**
     * 将数据库中的完整设计 JSON 还原为事件设计。
     *
     * @param schemaJson 数据库中的事件设计
     * @param objectMapper JSON 反序列化工具
     * @return 结构化事件设计
     */
    public static EventDesignDto toEventSchemaDesign(String schemaJson, ObjectMapper objectMapper) {
        try {
            return toEventDesign(objectMapper.readValue(schemaJson, EventDesignDto.class));
        } catch (RuntimeException exception) {
            throw new IllegalStateException("事件 Schema 无法读取");
        }
    }
    /**
     * 使用数据库中登记的完整事件设计创建脚本转译请求。
     *
     * @param source 原始脚本请求
     * @param design 数据库中的权威事件设计
     * @return 补齐权威设计后的请求
     */
    public static EventScriptTranslateParam toEventScriptTranslateParam(EventScriptTranslateParam source, EventDesignDto design) {
        EventScriptTranslateParam result = new EventScriptTranslateParam();
        result.setEventScript(source.getEventScript());
        result.setEventDesign(toEventDesign(design));
        return result;
    }
    /**
     * 复制模型生成的日志，补齐基础标识和时间。
     *
     * @param source 模型生成的日志响应
     * @param eventIdentifier 设计中的稳定事件编码
     * @return 保留明文属性值的日志转换响应
     */
    public static EventScriptTranslationVo toTranslation(EventScriptTranslationVo source, String eventIdentifier) {
        List<EventLogParam> eventLogs = new ArrayList<>();
        if (source.getEventLogs() != null) {
            for (EventLogParam sourceLog : source.getEventLogs()) {
                if (sourceLog == null) {
                    throw new IllegalStateException("模型生成的日志格式无效");
                }
                EventLogParam targetLog = new EventLogParam();
                String eventTime = sourceLog.getEventTime();
                targetLog.setLogId(UUID.randomUUID().toString());
                targetLog.setEventName(eventIdentifier);
                targetLog.setEventTime(eventTime == null || eventTime.isBlank() ? Instant.now().toString() : eventTime);
                targetLog.setProperties(sourceLog.getProperties() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(sourceLog.getProperties()));
                eventLogs.add(targetLog);
            }
        }
        EventScriptTranslationVo result = new EventScriptTranslationVo();
        result.setGeneratedCount(eventLogs.size());
        result.setPersistenceState("未入库，仅返回转换结果");
        result.setEventLogs(eventLogs);
        return result;
    }
    /**
     * 创建日志副本并递归脱敏属性。
     *
     * @param source 原始日志
     * @return 脱敏后的日志副本
     */
    public static EventLogParam toSanitizedEventLog(EventLogParam source) {
        if (source == null) {
            return null;
        }
        EventLogParam target = new EventLogParam();
        target.setLogId(source.getLogId());
        target.setEventName(source.getEventName());
        target.setEventTime(source.getEventTime());
        target.setProperties(SensitiveDataMasker.maskProperties(source.getProperties() == null ? new LinkedHashMap<>() : source.getProperties()));
        return target;
    }
    /**
     * 创建单条日志的处理结果。
     *
     * @param logId 日志标识
     * @param state 处理状态
     * @param message 处理说明
     * @return 日志处理结果
     */
    public static EventLogResultVo toEventLogResultVo(String logId, String state, String message) {
        EventLogResultVo result = new EventLogResultVo();
        result.setLogId(logId);
        result.setState(state);
        result.setMessage(message);
        return result;
    }
    /**
     * 创建批量入库响应。
     *
     * @param receivedCount 接收条数
     * @param storedCount 入库条数
     * @param duplicateCount 重复条数
     * @param rejectedCount 拒绝条数
     * @param results 逐条处理结果
     * @return 批量入库结果
     */
    public static EventLogIngestVo toEventLogIngestVo(int receivedCount, int storedCount, int duplicateCount, int rejectedCount, List<String> validLogIds, long processingTimeMs, double averageLatencyMs, List<EventLogResultVo> results) {
        EventLogIngestVo result = new EventLogIngestVo();
        result.setReceivedCount(receivedCount);
        result.setStoredCount(storedCount);
        result.setDuplicateCount(duplicateCount);
        result.setRejectedCount(rejectedCount);
        result.setValidLogIds(validLogIds);
        result.setProcessingTimeMs(processingTimeMs);
        result.setAverageLatencyMs(averageLatencyMs);
        result.setResults(results);
        return result;
    }
    /**
     * 将数据库查询行转换为日志 PO。
     *
     * @param logId 日志标识
     * @param eventName 事件名
     * @param eventTime 事件发生时间
     * @param payloadJson 脱敏后的属性 JSON
     * @return 日志持久化对象
     */
    public static EventLogPo toEventLogPo(String logId, String eventName, Instant eventTime, String payloadJson) {
        EventLogPo result = new EventLogPo();
        result.setLogId(logId);
        result.setEventName(eventName);
        result.setEventTime(eventTime);
        result.setPayloadJson(payloadJson);
        return result;
    }
    /**
     * 创建指标计算结果。
     *
     * @param metricName 指标名称
     * @param eventName 事件名称
     * @param operation 受限计算操作
     * @param value 计算结果
     * @param matchedEventCount 匹配事件数
     * @param calculatedValueCount 参与聚合的值数量
     * @param state 处理状态
     * @return 指标结果
     */
    public static MetricResultVo toMetricResultVo(String metricName, String eventName, String operation, String value, int matchedEventCount, int calculatedValueCount, String state) {
        MetricResultVo result = new MetricResultVo();
        result.setMetricName(metricName);
        result.setEventName(eventName);
        result.setOperation(operation);
        result.setValue(value);
        result.setMatchedEventCount(matchedEventCount);
        result.setCalculatedValueCount(calculatedValueCount);
        result.setState(state);
        return result;
    }
    /**
     * 创建多个指标的接口响应。
     *
     * @param results 指标结果列表
     * @return 指标计算响应
     */
    public static MetricCalculateVo toMetricCalculateVo(List<MetricResultVo> results, List<MetricCalculationPlanVo> plans) {
        MetricCalculateVo result = new MetricCalculateVo();
        result.setMetricCount(results.size());
        result.setResults(results);
        result.setPlans(plans);
        return result;
    }
    /**
     * 创建经字段白名单校验的指标计划展示对象。
     *
     * @param metricName 指标名称
     * @param eventCode 事件编码
     * @param operation 受限聚合方式
     * @param fieldName 已校验的属性名
     * @param fieldMapping 属性字段映射
     * @param queryPreview 参数化 SQL 参考文本
     * @return 前端可展示的计算计划
     */
    public static MetricCalculationPlanVo toMetricCalculationPlanVo(String metricName, String eventCode, String operation, String fieldName, String fieldMapping, String queryPreview) {
        MetricCalculationPlanVo result = new MetricCalculationPlanVo();
        result.setMetricName(metricName);
        result.setEventCode(eventCode);
        result.setOperation(operation);
        result.setFieldName(fieldName);
        result.setFieldMapping(fieldMapping);
        result.setQueryPreview(queryPreview);
        return result;
    }
    /**
     * 复制并规范化模型生成的指标计划。
     *
     * @param source 原始指标计划
     * @param eventCode 当前工作流的稳定事件编码
     * @return 使用稳定事件编码的计划副本
     */
    public static MetricPlanDto toMetricPlanDto(MetricPlanDto source, String eventCode) {
        MetricPlanDto result = new MetricPlanDto();
        if (source == null) {
            return result;
        }
        result.setMetricName(source.getMetricName());
        result.setEventName(eventCode == null || eventCode.isBlank() ? source.getEventName() : eventCode);
        result.setOperation(source.getOperation());
        result.setFieldName(source.getFieldName());
        result.setStartTime(source.getStartTime());
        result.setEndTime(source.getEndTime());
        result.setFilterField(source.getFilterField());
        result.setFilterValue(source.getFilterValue());
        List<MetricFilterDto> filters = new ArrayList<>();
        if (source.getFilters() != null) {
            for (MetricFilterDto sourceFilter : source.getFilters()) {
                if (sourceFilter == null) {
                    continue;
                }
                MetricFilterDto filter = new MetricFilterDto();
                filter.setFieldName(sourceFilter.getFieldName());
                filter.setValue(sourceFilter.getValue());
                filters.add(filter);
            }
        }
        result.setFilters(filters);
        return result;
    }
    /**
     * 构造指标计划上下文，不包含日志编号或日志属性值。
     * @param param 指标计算请求
     * @param eventCode 当前事件编码
     * @param availableFields 当前事件属性名
     * @param availableEventNames 数据库中的事件编码
     * @return 提供给模型的指标计划上下文
     */
    public static Map<String, Object> toMetricPlanningInput(MetricCalculateParam param, String eventCode, List<String> availableFields, List<String> availableEventNames) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("metricRequirements", param.getMetricRequirements());
        input.put("eventCode", eventCode);
        input.put("availableFields", availableFields);
        input.put("availableEventNames", availableEventNames);
        return input;
    }
    /**
     * 创建统一错误响应。
     *
     * @param message 对外错误信息
     * @return 错误响应对象
     */
    public static ApiErrorVo toApiErrorVo(String message) {
        ApiErrorVo result = new ApiErrorVo();
        result.setMessage(message);
        return result;
    }
}
