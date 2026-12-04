package org.example.agentpractice.dto;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventDesignDto {
    // 埋点事件的稳定编码。
    private String eventCode;
    // 埋点事件名称。
    private String eventName;
    // 事件对应的业务目的。
    private String businessPurpose;
    // 触发事件的业务条件。
    private String triggerCondition;
    // 事件的触发时机。
    private String triggerTiming;
    // 事件上报频率要求。
    private String reportingFrequency;
    // 事件上报渠道。
    private String reportingChannel;
    // 事件参数定义及隐私属性。
    private String eventParameters;
    // 用于阶段三动态校验的结构化事件字段定义。
    private List<EventFieldDto> eventFields;
    // 事件数据的隐私处理要求。
    private String privacyRequirements;
    // 该事件支持的业务指标。
    private String relatedMetrics;
}
