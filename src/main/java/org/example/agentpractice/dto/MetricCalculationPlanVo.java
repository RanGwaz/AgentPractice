package org.example.agentpractice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MetricCalculationPlanVo {
    // 指标名称。
    private String metricName;
    // 事件编码。
    private String eventCode;
    // 受限聚合操作。
    private String operation;
    // 映射到的事件字段。
    private String fieldName;
    // 字段映射说明。
    private String fieldMapping;
    // 仅供阅读的参数化 SQL 逻辑预览，不会被执行。
    private String queryPreview;
}
