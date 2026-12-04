package org.example.agentpractice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventScriptTranslateParam {
    // 待转换的脚本或事件描述文本。
    private String eventScript;
    // 阶段一生成的事件设计。
    private EventDesignDto eventDesign;
}
