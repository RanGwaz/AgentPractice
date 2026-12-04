package org.example.agentpractice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MetricFilterDto {
    // 必须存在于事件 Schema 中的筛选字段。
    private String fieldName;
    // 与字段值完全匹配的筛选值。
    private String value;
}
