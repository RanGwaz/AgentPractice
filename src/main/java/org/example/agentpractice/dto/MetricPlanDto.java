package org.example.agentpractice.dto;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MetricPlanDto {
    // 指标展示名称。
    private String metricName;
    // 指标所针对的事件名称。
    private String eventName;
    // 受限操作：COUNT、SUM、AVG 或 COUNT_DISTINCT。
    private String operation;
    // 聚合或去重所使用的事件属性。
    private String fieldName;
    // 可选时间范围起点，含起点。
    private String startTime;
    // 可选时间范围终点，不含终点。
    private String endTime;
    // 可选的属性筛选字段。
    private String filterField;
    // 属性筛选值。
    private String filterValue;
    // 可组合的多个属性筛选条件。
    private List<MetricFilterDto> filters;
}
