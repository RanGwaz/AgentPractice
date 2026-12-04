package org.example.agentpractice.po;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventSchemaPo {
    // 稳定的埋点事件编码。
    private String eventCode;
    // 埋点事件名称。
    private String eventName;
    // 结构化事件设计 JSON。
    private String schemaJson;
}
