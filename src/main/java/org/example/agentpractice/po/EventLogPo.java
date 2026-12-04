package org.example.agentpractice.po;

import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventLogPo {
    // 数据库中的日志唯一标识。
    private String logId;
    // 事件名称。
    private String eventName;
    // 标准化后的 UTC 事件时间。
    private Instant eventTime;
    // 已脱敏的事件属性 JSON。
    private String payloadJson;
}
