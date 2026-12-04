package org.example.agentpractice.controller;

import org.example.agentpractice.delegate.EventPipelineDelegate;
import org.example.agentpractice.dto.EventDesignParam;
import org.example.agentpractice.dto.EventDesignVo;
import org.example.agentpractice.dto.EventLogIngestParam;
import org.example.agentpractice.dto.EventLogIngestVo;
import org.example.agentpractice.dto.EventScriptTranslateParam;
import org.example.agentpractice.dto.EventScriptTranslationVo;
import org.example.agentpractice.dto.MetricCalculateParam;
import org.example.agentpractice.dto.MetricCalculateVo;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/tracking")
public class EventPipelineController {
    @Autowired
    private EventPipelineDelegate eventPipelineDelegate;

    /**
     * 根据场景与指标需求生成埋点设计。
     *
     * @param param 点位设计请求
     * @return 设计内容和字段完整度
     */
    @PostMapping("/design")
    public EventDesignVo design(@RequestBody EventDesignParam param) {
        return eventPipelineDelegate.design(param);
    }
    /**
     * 流式生成点位设计并通过服务端事件返回模型片段。
     *
     * @param param 点位设计请求
     * @return 点位设计流
     */
    @PostMapping(value = "/design/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter designStream(@RequestBody EventDesignParam param) {
        return eventPipelineDelegate.designStream(param);
    }
    /**
     * 将事件脚本转换为日志样例，不执行入库。
     *
     * @param param 脚本和点位设计
     * @return 日志转换结果
     */
    @PostMapping("/translate")
    public EventScriptTranslationVo translate(@RequestBody EventScriptTranslateParam param) {
        return eventPipelineDelegate.translate(param);
    }
    /**
     * 校验、脱敏并批量接收入库日志。
     *
     * @param param 日志批次
     * @return 每条日志的处理状态
     */
    @PostMapping({"/logs/ingest", "/logs"})
    public EventLogIngestVo ingest(@RequestBody EventLogIngestParam param) {
        return eventPipelineDelegate.ingest(param);
    }
    /**
     * 根据自然语言需求计算日志指标。
     *
     * @param param 指标需求
     * @return 指标计算结果
     */
    @PostMapping({"/metrics/calculate", "/metrics"})
    public MetricCalculateVo calculate(@RequestBody MetricCalculateParam param) {
        return eventPipelineDelegate.calculate(param);
    }
}
