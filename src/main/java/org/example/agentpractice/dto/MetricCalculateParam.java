package org.example.agentpractice.dto;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MetricCalculateParam {
    // 用户希望计算的一个或多个指标。
    private String metricRequirements;
    // 当前工作流的稳定事件编码，由前端自动传入。
    private String eventCode;
    // 当前日志样例中实际存在的属性名，由前端自动传入。
    private List<String> availableFields;
    // 当前工作流确认入库的日志编号，用于隔离历史数据。
    private List<String> logIds;
}
