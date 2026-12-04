package org.example.agentpractice.service;

import org.example.agentpractice.converter.BeanConverter;
import org.example.agentpractice.dto.EventLogParam;
import org.example.agentpractice.dto.EventScriptTranslateParam;
import org.example.agentpractice.dto.EventScriptTranslationVo;
import org.example.agentpractice.dto.EventDesignDto;
import org.example.agentpractice.repository.EventSchemaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class EventScriptTranslationService {
    @Autowired
    private PromptedLlmService promptedLlmService;
    @Autowired
    private AiJsonParser aiJsonParser;
    @Autowired
    private EventSchemaRepository eventSchemaRepository;

    /**
     * 将事件脚本转成脱敏日志样例，不执行脚本且不写入数据库。
     *
     * @param param 脚本内容和点位设计
     * @return 转换后的日志样例
     */
    public EventScriptTranslationVo translate(EventScriptTranslateParam param) {
        if (param == null || param.getEventScript() == null || param.getEventScript().isBlank()) {
            throw new IllegalArgumentException("事件脚本不能为空");
        }
        if (param.getEventDesign() == null || isBlank(param.getEventDesign().getEventCode())) {
            throw new IllegalArgumentException("请提供有效的埋点设计");
        }
        EventDesignDto registeredDesign = eventSchemaRepository.findDesign(param.getEventDesign().getEventCode());
        if (registeredDesign == null) {
            throw new IllegalArgumentException("请先完成阶段一并登记事件 Schema");
        }
        EventScriptTranslateParam trustedParam = BeanConverter.toEventScriptTranslateParam(param, registeredDesign);
        EventScriptTranslationVo result = aiJsonParser.parse(promptedLlmService.generate("event-script-translation.txt", trustedParam), EventScriptTranslationVo.class);
        if (result == null || result.getEventLogs() == null) {
            throw new IllegalStateException("模型未生成日志内容");
        }
        if (result.getEventLogs().size() > 1000) {
            throw new IllegalStateException("模型生成的日志数量超出限制");
        }
        for (EventLogParam eventLog : result.getEventLogs()) {
            if (eventLog == null) {
                throw new IllegalStateException("模型生成的日志格式无效");
            }
        }
        String eventIdentifier = registeredDesign.getEventCode();
        return BeanConverter.toTranslation(result, eventIdentifier);
    }
    /**
     * 判断字符串是否为空。
     * @param value 待判断文本
     * @return 为空时返回 true
     */
    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
