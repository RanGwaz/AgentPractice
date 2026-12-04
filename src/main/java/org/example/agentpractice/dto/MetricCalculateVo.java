package org.example.agentpractice.dto;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MetricCalculateVo {
    // 本次解析出的指标数量。
    private int metricCount;
    // 每个指标的确定性计算结果。
    private List<MetricResultVo> results;
    // 模型生成并经字段白名单校验的计算计划预览。
    private List<MetricCalculationPlanVo> plans;
}
