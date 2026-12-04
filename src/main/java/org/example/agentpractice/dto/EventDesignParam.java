package org.example.agentpractice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventDesignParam {
    // 需要设计埋点的业务场景。
    private String sceneDescription;
    // 希望计算的业务指标。
    private String metricRequirements;
    // 可选的字段字典及字段含义。
    private String dataDictionary;
}
