package org.example.agentpractice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventLogResultVo {
    // 脱敏后的日志标识。
    private String logId;
    // 已入库、重复已忽略或已拒绝。
    private String state;
    // 简短处理说明，不包含原始敏感值。
    private String message;
}
