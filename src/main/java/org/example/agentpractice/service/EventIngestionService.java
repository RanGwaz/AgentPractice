package org.example.agentpractice.service;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.example.agentpractice.converter.BeanConverter;
import org.example.agentpractice.dto.EventLogIngestParam;
import org.example.agentpractice.dto.EventLogIngestVo;
import org.example.agentpractice.dto.EventLogParam;
import org.example.agentpractice.dto.EventLogResultVo;
import org.example.agentpractice.repository.EventLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class EventIngestionService {
    @Autowired
    private EventLogRepository eventLogRepository;
    @Autowired
    private ObjectMapper objectMapper;
    // 单批允许接收的最大日志数。
    @Value("${tracking.ingest.max-batch-size:1000}")
    private int maxBatchSize;

    /**
     * 批量脱敏、校验、去重并保存有效日志。
     *
     * @param param 待处理的日志批次
     * @return 批次汇总和逐条处理状态
     */
    public EventLogIngestVo ingest(EventLogIngestParam param) {
        if (param == null || param.getEventLogs() == null) {
            throw new IllegalArgumentException("事件日志列表不能为空");
        }
        if (param.getEventLogs().size() > maxBatchSize) {
            throw new IllegalArgumentException("单批日志数量超出限制");
        }
        List<EventLogResultVo> itemResults = new ArrayList<>();
        List<EventLogParam> validLogs = new ArrayList<>();
        Map<String, Integer> validResultIndexes = new LinkedHashMap<>();
        Set<String> seenIds = new HashSet<>();
        int duplicateCount = 0;
        int rejectedCount = 0;
        for (EventLogParam sourceLog : param.getEventLogs()) {
            EventLogParam eventLog = BeanConverter.toSanitizedEventLog(sourceLog);
            EventLogResultVo itemResult = validate(eventLog);
            int resultIndex = itemResults.size();
            itemResults.add(itemResult);
            if ("待入库".equals(itemResult.getState())) {
                if (!seenIds.add(itemResult.getLogId())) {
                    itemResults.set(resultIndex, BeanConverter.toEventLogResultVo(itemResult.getLogId(), "重复已忽略", "本批次存在相同日志标识"));
                    duplicateCount++;
                } else {
                    validLogs.add(eventLog);
                    validResultIndexes.put(eventLog.getLogId(), resultIndex);
                }
            } else {
                rejectedCount++;
            }
        }
        Set<String> existingIds = eventLogRepository.findExistingIds(validLogs.stream().map(EventLogParam::getLogId).toList());
        List<EventLogParam> logsToSave = new ArrayList<>();
        for (EventLogParam eventLog : validLogs) {
            int resultIndex = validResultIndexes.get(eventLog.getLogId());
            if (existingIds.contains(eventLog.getLogId())) {
                itemResults.set(resultIndex, BeanConverter.toEventLogResultVo(eventLog.getLogId(), "重复已忽略", "日志标识已存在"));
                duplicateCount++;
            } else {
                logsToSave.add(eventLog);
            }
        }
        Set<String> insertedIds = eventLogRepository.saveBatch(logsToSave);
        int storedCount = insertedIds.size();
        for (EventLogParam eventLog : logsToSave) {
            int resultIndex = validResultIndexes.get(eventLog.getLogId());
            if (insertedIds.contains(eventLog.getLogId())) {
                itemResults.set(resultIndex, BeanConverter.toEventLogResultVo(eventLog.getLogId(), "已入库", "日志已校验并保存"));
            } else {
                itemResults.set(resultIndex, BeanConverter.toEventLogResultVo(eventLog.getLogId(), "重复已忽略", "日志标识已在并发请求中写入"));
                duplicateCount++;
            }
        }
        return BeanConverter.toEventLogIngestVo(param.getEventLogs().size(), storedCount, duplicateCount, rejectedCount, itemResults);
    }
    /**
     * 校验单条日志的标识、事件名、时间和属性大小。
     *
     * @param eventLog 已脱敏日志
     * @return 单条日志校验结果
     */
    private EventLogResultVo validate(EventLogParam eventLog) {
        if (eventLog == null) {
            return BeanConverter.toEventLogResultVo("未知", "已拒绝", "日志内容不能为空");
        }
        String logId = eventLog.getLogId();
        String eventName = eventLog.getEventName();
        if (logId == null || logId.isBlank() || logId.length() > 128) {
            return BeanConverter.toEventLogResultVo(logId == null ? "未知" : logId, "已拒绝", "日志标识缺失或长度无效");
        }
        if (eventName == null || eventName.isBlank() || eventName.length() > 256) {
            return BeanConverter.toEventLogResultVo(logId, "已拒绝", "事件名称缺失或长度无效");
        }
        if (eventLog.getEventTime() == null || eventLog.getEventTime().isBlank()) {
            return BeanConverter.toEventLogResultVo(logId, "已拒绝", "事件时间不能为空");
        }
        try {
            OffsetDateTime.parse(eventLog.getEventTime());
        } catch (DateTimeParseException exception) {
            return BeanConverter.toEventLogResultVo(logId, "已拒绝", "事件时间须为带时区的 ISO-8601 格式");
        }
        if (objectMapper.writeValueAsBytes(eventLog.getProperties()).length > 16384) {
            return BeanConverter.toEventLogResultVo(logId, "已拒绝", "事件属性超出单条日志长度限制");
        }
        return BeanConverter.toEventLogResultVo(logId, "待入库", "日志格式有效");
    }
}
