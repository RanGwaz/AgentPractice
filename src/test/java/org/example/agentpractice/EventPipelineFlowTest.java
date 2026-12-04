package org.example.agentpractice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.example.agentpractice.config.DeepSeekChatModelProvider;
import org.example.agentpractice.delegate.EventPipelineDelegate;
import org.example.agentpractice.dto.EventDesignParam;
import org.example.agentpractice.dto.EventDesignVo;
import org.example.agentpractice.dto.EventLogIngestParam;
import org.example.agentpractice.dto.EventLogIngestVo;
import org.example.agentpractice.dto.EventLogParam;
import org.example.agentpractice.dto.EventScriptTranslateParam;
import org.example.agentpractice.dto.EventScriptTranslationVo;
import org.example.agentpractice.dto.MetricCalculateParam;
import org.example.agentpractice.dto.MetricCalculateVo;
import org.example.agentpractice.repository.EventLogRepository;
import org.example.agentpractice.service.PromptedLlmService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@ActiveProfiles("test")
public class EventPipelineFlowTest {
    @Autowired
    private EventPipelineDelegate eventPipelineDelegate;
    @Autowired
    private EventLogRepository eventLogRepository;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private DeepSeekChatModelProvider deepSeekChatModelProvider;
    @MockitoBean
    private PromptedLlmService promptedLlmService;

    /**
     * 用虚构模型响应完整走通设计、转译、入库和指标计算。
     * @throws Exception 测试数据无法转换时抛出
     */
    @Test
    @DisplayName("四阶段串联：日志去重入库后准确计算三项指标")
    public void shouldRunAllFourStagesWithSyntheticData() throws Exception {
        String designResponse = """
                {"eventCode":"synthetic_action_v1","eventName":"虚构动作完成事件","businessPurpose":"虚构流程演示","triggerCondition":"合成动作完成","triggerTiming":"动作完成后","reportingFrequency":"每次","reportingChannel":"sample","eventParameters":"amount 为数字；chargedEnergyKwh 为数字","eventFields":[{"fieldName":"logId","fieldType":"string","databaseType":"VARCHAR","required":true,"fieldLocation":"ROOT","businessMeaning":"虚构日志标识","privacyRequirement":"虚构数据"},{"fieldName":"eventName","fieldType":"string","databaseType":"VARCHAR","required":true,"fieldLocation":"ROOT","businessMeaning":"虚构事件编码","privacyRequirement":"无"},{"fieldName":"eventTime","fieldType":"timestamp","databaseType":"TIMESTAMP","required":true,"fieldLocation":"ROOT","businessMeaning":"虚构事件时间","privacyRequirement":"无"},{"fieldName":"amount","fieldType":"number","databaseType":"DECIMAL","required":true,"fieldLocation":"PROPERTIES","businessMeaning":"虚构数值","privacyRequirement":"无"},{"fieldName":"chargedEnergyKwh","fieldType":"number","databaseType":"DECIMAL","required":false,"fieldLocation":"PROPERTIES","businessMeaning":"虚构能量","privacyRequirement":"无"},{"fieldName":"vin","fieldType":"string","databaseType":"VARCHAR","required":false,"fieldLocation":"PROPERTIES","businessMeaning":"合成车辆标识","privacyRequirement":"脱敏"},{"fieldName":"licensePlate","fieldType":"string","databaseType":"VARCHAR","required":false,"fieldLocation":"PROPERTIES","businessMeaning":"合成车牌","privacyRequirement":"脱敏"},{"fieldName":"mobile","fieldType":"string","databaseType":"VARCHAR","required":false,"fieldLocation":"PROPERTIES","businessMeaning":"合成手机号","privacyRequirement":"脱敏"},{"fieldName":"tspAccountId","fieldType":"string","databaseType":"VARCHAR","required":false,"fieldLocation":"PROPERTIES","businessMeaning":"合成账号","privacyRequirement":"遮蔽"},{"fieldName":"chargeMode","fieldType":"string","databaseType":"VARCHAR","required":false,"fieldLocation":"PROPERTIES","businessMeaning":"虚构模式","privacyRequirement":"无"},{"fieldName":"chargeResult","fieldType":"string","databaseType":"VARCHAR","required":false,"fieldLocation":"PROPERTIES","businessMeaning":"虚构结果","privacyRequirement":"无"}],"privacyRequirements":"敏感标识入库前脱敏","relatedMetrics":"事件数、总和、平均值"}
                """;
        String translationResponse = """
                {"eventLogs":[{"logId":"synthetic-log-001","eventName":"不一致的模型展示名","eventTime":"2000-01-01T00:00:00Z","properties":{"amount":8,"vin":"车辆标识虚构样例甲","licensePlate":"演示车牌甲","mobile":"演示手机号甲","tspAccountId":"虚构TSP账号甲"}},{"logId":"synthetic-log-002","eventName":"不一致的模型展示名","eventTime":"2000-01-01T00:01:00Z","properties":{"amount":12,"vin":"车辆标识虚构样例乙","licensePlate":"演示车牌乙","mobile":"演示手机号乙","tspAccountId":"虚构TSP账号乙"}}]}
                """;
        String metricResponse = """
                {"metrics":[{"metricName":"合成事件数","eventName":"错误展示名","operation":"COUNT","fieldName":"","startTime":"","endTime":"","filterField":"","filterValue":""},{"metricName":"合成数值总和","eventName":"错误展示名","operation":"SUM","fieldName":"amount","startTime":"","endTime":"","filterField":"","filterValue":""},{"metricName":"合成数值平均值","eventName":"错误展示名","operation":"AVG","fieldName":"amount","startTime":"","endTime":"","filterField":"","filterValue":""}]}
                """;
        when(promptedLlmService.generate(eq("event-design.txt"), any())).thenReturn(designResponse);
        when(promptedLlmService.generate(eq("event-script-translation.txt"), any())).thenReturn(translationResponse);
        when(promptedLlmService.generate(eq("metric-planning.txt"), any())).thenReturn(metricResponse);
        EventDesignParam designParam = objectMapper.readValue("""
                {"sceneDescription":"虚构的合成动作完成场景","metricRequirements":"统计事件数、amount 总和和平均值","dataDictionary":"amount: 数字"}
                """, EventDesignParam.class);
        EventDesignVo design = eventPipelineDelegate.design(designParam);
        assertTrue(design.isComplete());
        assertEquals(10, design.getPresentFieldCount());
        assertTrue(design.getEventDesign().getEventParameters().contains("chargedEnergyKwh"));
        EventScriptTranslateParam translateParam = objectMapper.readValue(objectMapper.writeValueAsString(Map.of("eventScript", "虚构脚本：合成动作完成后输出日志", "eventDesign", design.getEventDesign())), EventScriptTranslateParam.class);
        EventScriptTranslationVo translation = eventPipelineDelegate.translate(translateParam);
        assertEquals(2, translation.getGeneratedCount());
        assertEquals("未入库，仅返回转换结果", translation.getPersistenceState());
        assertEquals("synthetic_action_v1", translation.getEventLogs().get(0).getEventName());
        assertEquals("车辆标识虚构样例甲", translation.getEventLogs().get(0).getProperties().get("vin"));
        assertTrue(eventLogRepository.findExistingIds(translation.getEventLogs().stream().map(EventLogParam::getLogId).toList()).isEmpty());
        List<EventLogParam> submittedLogs = new ArrayList<>(translation.getEventLogs());
        submittedLogs.add(translation.getEventLogs().get(0));
        EventLogIngestParam ingestParam = objectMapper.readValue(objectMapper.writeValueAsString(Map.of("eventLogs", submittedLogs)), EventLogIngestParam.class);
        EventLogIngestVo ingestion = eventPipelineDelegate.ingest(ingestParam);
        assertEquals(3, ingestion.getReceivedCount());
        assertEquals(2, ingestion.getStoredCount());
        assertEquals(1, ingestion.getDuplicateCount());
        assertEquals(0, ingestion.getRejectedCount());
        assertEquals(2, eventLogRepository.findExistingIds(translation.getEventLogs().stream().map(EventLogParam::getLogId).toList()).size());
        Map<String, Object> storedProperties = eventLogRepository.readProperties(eventLogRepository.findLogs("synthetic_action_v1", null, null).get(0).getPayloadJson());
        assertFalse("车辆标识虚构样例甲".equals(storedProperties.get("vin")));
        assertEquals("[已脱敏]", storedProperties.get("tspAccountId"));
        Map<String, Object> metricRequest = Map.of("metricRequirements", "计算事件数、amount 总和、amount 平均值", "logIds", translation.getEventLogs().stream().map(EventLogParam::getLogId).toList());
        MetricCalculateParam metricParam = objectMapper.readValue(objectMapper.writeValueAsString(metricRequest), MetricCalculateParam.class);
        MetricCalculateVo metrics = eventPipelineDelegate.calculate(metricParam);
        assertEquals(3, metrics.getMetricCount());
        assertEquals("2", metrics.getResults().get(0).getValue());
        assertEquals("20", metrics.getResults().get(1).getValue());
        assertEquals("10", metrics.getResults().get(2).getValue());
        assertEquals("synthetic_action_v1", metrics.getResults().get(0).getEventName());
        assertFalse(metrics.getResults().stream().anyMatch(result -> "指标计划无效".equals(result.getState())));
    }
}
