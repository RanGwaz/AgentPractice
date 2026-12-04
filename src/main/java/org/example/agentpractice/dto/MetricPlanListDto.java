package org.example.agentpractice.dto;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MetricPlanListDto {
    // 模型生成的受限指标计算计划。
    private List<MetricPlanDto> metrics;
}
