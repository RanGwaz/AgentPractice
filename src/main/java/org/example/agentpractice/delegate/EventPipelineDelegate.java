package org.example.agentpractice.delegate;

import org.example.agentpractice.dto.EventDesignParam;
import org.example.agentpractice.dto.EventDesignVo;
import org.example.agentpractice.dto.EventLogIngestParam;
import org.example.agentpractice.dto.EventLogIngestVo;
import org.example.agentpractice.dto.EventScriptTranslateParam;
import org.example.agentpractice.dto.EventScriptTranslationVo;
import org.example.agentpractice.dto.MetricCalculateParam;
import org.example.agentpractice.dto.MetricCalculateVo;
import org.example.agentpractice.service.EventDesignService;
import org.example.agentpractice.service.EventIngestionService;
import org.example.agentpractice.service.EventScriptTranslationService;
import org.example.agentpractice.service.MetricCalculationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class EventPipelineDelegate {
    @Autowired
    private EventDesignService eventDesignService;
    @Autowired
    private EventScriptTranslationService eventScriptTranslationService;
    @Autowired
    private EventIngestionService eventIngestionService;
    @Autowired
    private MetricCalculationService metricCalculationService;

    /**
     * 调用点位设计服务。
     *
     * @param param 点位设计请求
     * @return 点位设计结果
     */
    public EventDesignVo design(EventDesignParam param) {
        return eventDesignService.design(param);
    }
    /**
     * 调用脚本转日志服务。
     *
     * @param param 脚本转换请求
     * @return 日志转换结果
     */
    public EventScriptTranslationVo translate(EventScriptTranslateParam param) {
        return eventScriptTranslationService.translate(param);
    }
    /**
     * 调用日志接收入库服务。
     *
     * @param param 日志接收请求
     * @return 日志处理结果
     */
    public EventLogIngestVo ingest(EventLogIngestParam param) {
        return eventIngestionService.ingest(param);
    }
    /**
     * 调用指标计算服务。
     *
     * @param param 指标计算请求
     * @return 指标计算结果
     */
    public MetricCalculateVo calculate(MetricCalculateParam param) {
        return metricCalculationService.calculate(param);
    }
}
