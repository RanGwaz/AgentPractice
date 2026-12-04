package org.example.agentpractice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.example.agentpractice.dto.MetricCalculateParam;
import org.example.agentpractice.dto.MetricCalculateVo;
import org.example.agentpractice.dto.MetricPlanDto;
import org.example.agentpractice.dto.MetricPlanListDto;
import org.example.agentpractice.dto.MetricResultVo;
import org.example.agentpractice.converter.BeanConverter;
import org.example.agentpractice.po.EventLogPo;
import org.example.agentpractice.repository.EventLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class MetricCalculationService {
    @Autowired
    private PromptedLlmService promptedLlmService;
    @Autowired
    private AiJsonParser aiJsonParser;
    @Autowired
    private EventLogRepository eventLogRepository;

    /**
     * 解析有限指标计划，并按计划读取日志后在 Java 中计算。
     *
     * @param param 自然语言指标需求
     * @return 各指标的计算结果
     */
    public MetricCalculateVo calculate(MetricCalculateParam param) {
        if (param == null || param.getMetricRequirements() == null || param.getMetricRequirements().isBlank()) {
            throw new IllegalArgumentException("指标需求不能为空");
        }
        if (param.getMetricRequirements().length() > 5000) {
            throw new IllegalArgumentException("指标需求超出长度限制");
        }
        if (param.getLogIds() != null && param.getLogIds().size() > 1000) {
            throw new IllegalArgumentException("本次指标计算关联的日志数量超出限制");
        }
        List<String> availableEventNames = eventLogRepository.findEventNames();
        String eventCode = param.getEventCode();
        if ((eventCode == null || eventCode.isBlank()) && availableEventNames.size() == 1) {
            eventCode = availableEventNames.get(0);
        }
        List<String> availableFields = param.getAvailableFields();
        if ((availableFields == null || availableFields.isEmpty()) && eventCode != null && !eventCode.isBlank()) {
            availableFields = eventLogRepository.findPropertyNames(eventCode);
        }
        if (availableFields == null) {
            availableFields = List.of();
        }
        MetricPlanListDto planList = aiJsonParser.parse(promptedLlmService.generate("metric-planning.txt", BeanConverter.toMetricPlanningInput(param, eventCode, availableFields, availableEventNames)), MetricPlanListDto.class);
        if (planList.getMetrics() == null || planList.getMetrics().isEmpty()) {
            throw new IllegalStateException("模型未生成可执行的指标计划");
        }
        if (planList.getMetrics().size() > 3) {
            throw new IllegalStateException("指标计划数量超出限制");
        }
        List<MetricResultVo> results = new ArrayList<>();
        for (MetricPlanDto plan : planList.getMetrics()) {
            if (eventCode != null && !eventCode.isBlank()) {
                plan.setEventName(eventCode);
            }
            results.add(calculateOne(plan, availableFields, param.getLogIds()));
        }
        return BeanConverter.toMetricCalculateVo(results);
    }
    /**
     * 校验单项指标计划并计算匹配日志。
     *
     * @param plan 模型生成的受限指标计划
     * @return 单项指标的计算结果
     */
    private MetricResultVo calculateOne(MetricPlanDto plan, List<String> availableFields, List<String> logIds) {
        if (plan == null || plan.getEventName() == null || plan.getEventName().isBlank()) {
            return invalidPlan(plan);
        }
        String operation = plan.getOperation() == null ? "" : plan.getOperation().trim().toUpperCase(Locale.ROOT);
        if (!List.of("COUNT", "SUM", "AVG", "COUNT_DISTINCT").contains(operation)) {
            return invalidPlan(plan);
        }
        if (!"COUNT".equals(operation) && (plan.getFieldName() == null || plan.getFieldName().isBlank())) {
            return invalidPlan(plan);
        }
        if (!"COUNT".equals(operation) && availableFields != null && !availableFields.isEmpty() && !availableFields.contains(plan.getFieldName())) {
            return invalidPlan(plan);
        }
        Instant startTime = parseTime(plan.getStartTime());
        Instant endTime = parseTime(plan.getEndTime());
        if (startTime != null && endTime != null && !startTime.isBefore(endTime)) {
            return invalidPlan(plan);
        }
        String eventName = plan.getEventName();
        List<EventLogPo> events = eventLogRepository.findLogs(eventName, startTime, endTime, logIds);
        List<Map<String, Object>> matchedProperties = new ArrayList<>();
        for (EventLogPo event : events) {
            Map<String, Object> properties = eventLogRepository.readProperties(event.getPayloadJson());
            if (matchesFilter(properties, plan)) {
                matchedProperties.add(properties);
            }
        }
        String state = matchedProperties.isEmpty() ? "无匹配数据" : "成功";
        if ("COUNT".equals(operation)) {
            return BeanConverter.toMetricResultVo(plan.getMetricName(), eventName, operation, String.valueOf(matchedProperties.size()), matchedProperties.size(), matchedProperties.size(), state);
        }
        if ("COUNT_DISTINCT".equals(operation)) {
            Set<String> uniqueValues = new HashSet<>();
            for (Map<String, Object> properties : matchedProperties) {
                Object value = getFieldValue(properties, plan.getFieldName());
                if (value != null) {
                    uniqueValues.add(String.valueOf(value));
                }
            }
            return BeanConverter.toMetricResultVo(plan.getMetricName(), eventName, operation, String.valueOf(uniqueValues.size()), matchedProperties.size(), uniqueValues.size(), state);
        }
        BigDecimal sum = BigDecimal.ZERO;
        int numericCount = 0;
        for (Map<String, Object> properties : matchedProperties) {
            Object value = getFieldValue(properties, plan.getFieldName());
            if (value == null) {
                continue;
            }
            try {
                sum = sum.add(new BigDecimal(String.valueOf(value)));
                numericCount++;
            } catch (NumberFormatException exception) {
                continue;
            }
        }
        String value;
        if ("AVG".equals(operation)) {
            value = numericCount == 0 ? "0" : sum.divide(BigDecimal.valueOf(numericCount), 6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        } else {
            value = sum.stripTrailingZeros().toPlainString();
        }
        if (numericCount == 0) {
            state = "无可计算数值";
        }
        return BeanConverter.toMetricResultVo(plan.getMetricName(), eventName, operation, value, matchedProperties.size(), numericCount, state);
    }
    /**
     * 判断事件属性是否符合指标筛选条件。
     *
     * @param properties 事件属性
     * @param plan 指标计算计划
     * @return 符合条件时返回 true
     */
    private boolean matchesFilter(Map<String, Object> properties, MetricPlanDto plan) {
        if (plan.getFilterField() == null || plan.getFilterField().isBlank()) {
            return true;
        }
        Object value = getFieldValue(properties, plan.getFilterField());
        return value != null && String.valueOf(value).equals(plan.getFilterValue());
    }
    /**
     * 按点分路径读取事件属性中的值。
     *
     * @param properties 事件属性
     * @param fieldName 属性路径
     * @return 属性值，不存在时返回 null
     */
    private Object getFieldValue(Map<String, Object> properties, String fieldName) {
        Object current = properties;
        for (String part : fieldName.split("\\.")) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(part);
        }
        return current;
    }
    /**
     * 将可选 ISO-8601 时间转换为 UTC 时间点。
     *
     * @param value 带时区的时间文本
     * @return UTC 时间点；空文本返回 null
     */
    private Instant parseTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("指标时间范围须为带时区的 ISO-8601 格式");
        }
    }
    /**
     * 生成无效计划的结果项。
     *
     * @param plan 待报告的指标计划
     * @return 标记为无效的指标结果
     */
    private MetricResultVo invalidPlan(MetricPlanDto plan) {
        return BeanConverter.toMetricResultVo(plan == null ? "未命名指标" : plan.getMetricName(), plan == null ? "" : plan.getEventName(), plan == null ? "" : plan.getOperation(), "", 0, 0, "指标计划无效");
    }
}
