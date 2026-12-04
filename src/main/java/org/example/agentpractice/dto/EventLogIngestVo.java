package org.example.agentpractice.dto;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventLogIngestVo {
    // 本批次接收的日志条数。
    private int receivedCount;
    // 成功写入数据库的日志条数。
    private int storedCount;
    // 被幂等规则过滤的重复日志条数。
    private int duplicateCount;
    // 未通过格式校验的日志条数。
    private int rejectedCount;
    // 本批次格式有效的唯一日志编号，用于阶段四限定计算范围。
    private List<String> validLogIds;
    // 本批次从接收到完成处理的总耗时。
    private long processingTimeMs;
    // 单次接口处理耗时；压测结果按并发请求计算平均值。
    private double averageLatencyMs;
    // 每条日志的处理状态。
    private List<EventLogResultVo> results;
}
