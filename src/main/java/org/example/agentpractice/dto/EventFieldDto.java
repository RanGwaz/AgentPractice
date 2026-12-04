package org.example.agentpractice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EventFieldDto {
    // 字段在事件日志中的名称。
    private String fieldName;
    // 校验类型：string、number、boolean、timestamp 或 json。
    private String fieldType;
    // 建议的数据库类型。
    private String databaseType;
    // 是否为必填字段。
    private boolean required;
    // 字段位于日志根节点还是 properties 对象。
    private String fieldLocation;
    // 字段的业务含义。
    private String businessMeaning;
    // 字段的隐私处理要求。
    private String privacyRequirement;
}
