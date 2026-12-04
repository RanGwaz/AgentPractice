package org.example.agentpractice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ApiErrorVo {
    // 面向接口调用方的简短错误信息。
    private String message;
}
