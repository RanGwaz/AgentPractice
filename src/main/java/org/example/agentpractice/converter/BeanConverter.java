package org.example.agentpractice.converter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.example.agentpractice.dto.ApiErrorVo;
import org.example.agentpractice.dto.EventDesignDto;
import org.example.agentpractice.dto.EventDesignVo;
import org.example.agentpractice.dto.EventLogIngestVo;
import org.example.agentpractice.dto.EventLogParam;
import org.example.agentpractice.dto.EventLogResultVo;
import org.example.agentpractice.dto.EventScriptTranslationVo;
import org.example.agentpractice.dto.MetricCalculateParam;
import org.example.agentpractice.dto.MetricCalculateVo;
import org.example.agentpractice.dto.MetricResultVo;
import org.example.agentpractice.po.EventLogPo;
import org.example.agentpractice.util.SensitiveDataMasker;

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
    public static EventLogIngestVo toEventLogIngestVo(int receivedCount, int storedCount, int duplicateCount, int rejectedCount, List<EventLogResultVo> results) {
        EventLogIngestVo result = new EventLogIngestVo();
        result.setReceivedCount(receivedCount);
        result.setStoredCount(storedCount);
        result.setDuplicateCount(duplicateCount);
        result.setRejectedCount(rejectedCount);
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
    public static MetricCalculateVo toMetricCalculateVo(List<MetricResultVo> results) {
        MetricCalculateVo result = new MetricCalculateVo();
        result.setMetricCount(results.size());
        result.setResults(results);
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
