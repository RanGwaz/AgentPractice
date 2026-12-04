package org.example.agentpractice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MetricResultVo {
    // 指标名称。
    private String metricName;
    // 被计算的事件名称。
    private String eventName;
    // 实际执行的受限聚合操作。
    private String operation;
    // 指标计算值，使用十进制字符串避免精度丢失。
    private String value;
    // 通过时间和属性筛选的事件数。
    private int matchedEventCount;
    // 实际参与数值聚合或去重的值数量。
    private int calculatedValueCount;
    // 成功、无数据、无数值或计划无效。
    private String state;
}
