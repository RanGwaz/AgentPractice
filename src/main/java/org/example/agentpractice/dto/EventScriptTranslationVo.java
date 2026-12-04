package org.example.agentpractice.dto;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventScriptTranslationVo {
    // 本次生成的日志条数。
    private int generatedCount;
    // 阶段二只返回结果，不写数据库。
    private String persistenceState;
    // 转换后的事件日志。
    private List<EventLogParam> eventLogs;
}
