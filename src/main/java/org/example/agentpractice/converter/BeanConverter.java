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
import org.example.agentpractice.dto.MetricCalculateVo;
import org.example.agentpractice.dto.MetricResultVo;
import org.example.agentpractice.po.EventLogPo;
import org.example.agentpractice.util.SensitiveDataMasker;

public class BeanConverter {
    /**
     * 复制点位设计并统一处理各字段脱敏。
     *
     * @param source 模型返回的点位设计
     * @return 脱敏后的点位设计
     */
    public static EventDesignDto toSanitizedEventDesign(EventDesignDto source) {
        EventDesignDto target = new EventDesignDto();
        target.setEventCode(SensitiveDataMasker.maskText(source.getEventCode()));
        target.setEventName(SensitiveDataMasker.maskText(source.getEventName()));
        target.setBusinessPurpose(SensitiveDataMasker.maskText(source.getBusinessPurpose()));
        target.setTriggerCondition(SensitiveDataMasker.maskText(source.getTriggerCondition()));
        target.setTriggerTiming(SensitiveDataMasker.maskText(source.getTriggerTiming()));
        target.setReportingFrequency(SensitiveDataMasker.maskText(source.getReportingFrequency()));
        target.setReportingChannel(SensitiveDataMasker.maskText(source.getReportingChannel()));
        target.setEventParameters(SensitiveDataMasker.maskText(source.getEventParameters()));
        target.setPrivacyRequirements(SensitiveDataMasker.maskText(source.getPrivacyRequirements()));
        target.setRelatedMetrics(SensitiveDataMasker.maskText(source.getRelatedMetrics()));
        return target;
    }
    /**
     * 将点位设计转成字段名与字段值映射，用于必填校验。
     *
     * @param design 脱敏后的点位设计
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
     * @param design 脱敏后的设计内容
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
     * 复制模型生成的日志，补齐基础标识和时间并脱敏。
     *
     * @param source 模型生成的日志响应
     * @param fallbackEventName 设计中的默认事件名
     * @return 转换后的脱敏日志响应
     */
    public static EventScriptTranslationVo toSanitizedTranslation(EventScriptTranslationVo source, String fallbackEventName) {
        List<EventLogParam> eventLogs = new ArrayList<>();
        if (source.getEventLogs() != null) {
            for (EventLogParam sourceLog : source.getEventLogs()) {
                if (sourceLog == null) {
                    throw new IllegalStateException("模型生成的日志格式无效");
                }
                EventLogParam targetLog = new EventLogParam();
                String logId = sourceLog.getLogId();
                String eventName = sourceLog.getEventName();
                String eventTime = sourceLog.getEventTime();
                targetLog.setLogId(SensitiveDataMasker.maskText(logId == null || logId.isBlank() ? UUID.randomUUID().toString() : logId));
                targetLog.setEventName(SensitiveDataMasker.maskText(eventName == null || eventName.isBlank() ? fallbackEventName : eventName));
                targetLog.setEventTime(eventTime == null || eventTime.isBlank() ? Instant.now().toString() : eventTime);
                targetLog.setProperties(SensitiveDataMasker.maskProperties(sourceLog.getProperties() == null ? new LinkedHashMap<>() : sourceLog.getProperties()));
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
        target.setLogId(SensitiveDataMasker.maskText(source.getLogId()));
        target.setEventName(SensitiveDataMasker.maskText(source.getEventName()));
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
        result.setMetricName(SensitiveDataMasker.maskText(metricName));
        result.setEventName(SensitiveDataMasker.maskText(eventName));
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
