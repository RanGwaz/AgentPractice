package org.example.agentpractice.dto;

import java.util.Map;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventLogParam {
    // 日志唯一标识，用于幂等去重。
    private String logId;
    // 事件名称。
    private String eventName;
    // 事件发生时间，须带时区。
    private String eventTime;
    // 事件属性，入库前会递归脱敏。
    private Map<String, Object> properties;
}
