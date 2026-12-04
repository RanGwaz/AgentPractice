package org.example.agentpractice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MetricCalculateParam {
    // 用户希望计算的一个或多个指标。
    private String metricRequirements;
}
