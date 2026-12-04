package org.example.agentpractice.dto;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventLogIngestParam {
    // 等待校验和入库的事件日志列表。
    private List<EventLogParam> eventLogs;
}
