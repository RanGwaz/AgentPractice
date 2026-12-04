package org.example.agentpractice.dto;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventDesignVo {
    // 十个必需字段是否全部非空。
    private boolean complete;
    // 当前已填写字段数量。
    private int presentFieldCount;
    // 必需字段总数。
    private int requiredFieldCount;
    // 尚未填写的字段名称。
    private List<String> missingFields;
    // 模型生成的埋点设计。
    private EventDesignDto eventDesign;
}
