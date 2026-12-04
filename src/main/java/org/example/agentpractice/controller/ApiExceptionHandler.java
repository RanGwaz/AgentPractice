package org.example.agentpractice.controller;

import org.example.agentpractice.converter.BeanConverter;
import org.example.agentpractice.dto.ApiErrorVo;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    /**
     * 将输入校验错误转换成 HTTP 400。
     *
     * @param exception 校验异常
     * @return 对外错误响应
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorVo> handleBadRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(BeanConverter.toApiErrorVo(exception.getMessage()));
    }
    /**
     * 将未预期异常转换成不泄漏内部信息的 HTTP 500。
     *
     * @param exception 服务异常
     * @return 通用错误响应
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorVo> handleInternalError(Exception exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(BeanConverter.toApiErrorVo("服务处理失败，请查看脱敏后的服务状态"));
    }
}
