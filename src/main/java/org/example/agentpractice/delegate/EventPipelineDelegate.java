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
import java.io.IOException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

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
     * 编排点位设计的模型流式生成并转发服务端事件。
     *
     * @param param 点位设计请求
     * @return 点位设计流
     */
    public SseEmitter designStream(EventDesignParam param) {
        SseEmitter emitter = new SseEmitter(600000L);
        eventDesignService.designStream(param, token -> sendStreamEvent(emitter, "token", token), design -> {
            sendStreamEvent(emitter, "complete", design);
            emitter.complete();
        }, exception -> {
            sendStreamEvent(emitter, "error", exception.getMessage());
            emitter.complete();
        });
        return emitter;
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
    /**
     * 发送一个服务端事件；客户端断开时结束该响应。
     *
     * @param emitter 当前流式响应
     * @param eventName 事件名称
     * @param data 事件数据
     */
    private void sendStreamEvent(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(data));
        } catch (IOException exception) {
            emitter.completeWithError(exception);
        }
    }
}
