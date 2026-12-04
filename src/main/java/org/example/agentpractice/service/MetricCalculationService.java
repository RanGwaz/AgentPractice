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
import org.example.agentpractice.dto.MetricCalculationPlanVo;
import org.example.agentpractice.dto.EventFieldDto;
import org.example.agentpractice.dto.MetricFilterDto;
import org.example.agentpractice.dto.MetricResultVo;
import org.example.agentpractice.converter.BeanConverter;
import org.example.agentpractice.po.EventLogPo;
import org.example.agentpractice.repository.EventLogRepository;
import org.example.agentpractice.repository.EventSchemaRepository;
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
    @Autowired
    private EventSchemaRepository eventSchemaRepository;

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
        if (param.getLogIds() != null && param.getLogIds().size() > 1000) {
            throw new IllegalArgumentException("本次指标计算关联的日志数量超出限制");
        }
        List<String> availableEventNames = eventSchemaRepository.findEventCodes();
        String eventCode = param.getEventCode();
        if ((eventCode == null || eventCode.isBlank()) && availableEventNames.size() == 1) {
            eventCode = availableEventNames.get(0);
        }
        List<EventFieldDto> schemaFields = eventCode == null || eventCode.isBlank() ? List.of() : eventSchemaRepository.findFields(eventCode);
        List<String> availableFields = schemaFields.stream().filter(field -> "PROPERTIES".equals(field.getFieldLocation())).map(EventFieldDto::getFieldName).toList();
        if (availableFields.isEmpty() && eventCode != null && !eventCode.isBlank()) {
            availableFields = eventLogRepository.findPropertyNames(eventCode);
        }
        MetricPlanListDto planList = aiJsonParser.parse(promptedLlmService.generate("metric-planning.txt", BeanConverter.toMetricPlanningInput(param, eventCode, availableFields, availableEventNames)), MetricPlanListDto.class);
        if (planList.getMetrics() == null || planList.getMetrics().isEmpty()) {
            throw new IllegalStateException("模型未生成可执行的指标计划");
        }
        List<MetricResultVo> results = new ArrayList<>();
        List<MetricCalculationPlanVo> plans = new ArrayList<>();
        for (MetricPlanDto plan : planList.getMetrics()) {
            MetricPlanDto effectivePlan = BeanConverter.toMetricPlanDto(plan, eventCode);
            results.add(calculateOne(effectivePlan, availableFields, param.getLogIds()));
            if (isExecutable(effectivePlan, availableFields)) {
                plans.add(toCalculationPlan(effectivePlan, param.getLogIds()));
            }
        }
        return BeanConverter.toMetricCalculateVo(results, plans);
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
        if (plan.getFilters() != null && !plan.getFilters().isEmpty()) {
            for (MetricFilterDto filter : plan.getFilters()) {
                if (filter == null || filter.getFieldName() == null || !availableFields.contains(filter.getFieldName()) || filter.getValue() == null) {
                    return invalidPlan(plan);
                }
            }
        } else if (plan.getFilterField() != null && !plan.getFilterField().isBlank() && (availableFields == null || !availableFields.contains(plan.getFilterField()))) {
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
     * 判断指标计划是否只引用受支持的操作和已登记字段。
     *
     * @param plan 模型生成的指标计划
     * @param availableFields Schema 中允许使用的属性名
     * @return 可由 Java 安全执行时返回 true
     */
    private boolean isExecutable(MetricPlanDto plan, List<String> availableFields) {
        if (plan == null || plan.getEventName() == null || plan.getEventName().isBlank()) {
            return false;
        }
        String operation = plan.getOperation() == null ? "" : plan.getOperation().trim().toUpperCase(Locale.ROOT);
        if (!List.of("COUNT", "SUM", "AVG", "COUNT_DISTINCT").contains(operation)) {
            return false;
        }
        if (!"COUNT".equals(operation) && (plan.getFieldName() == null || !availableFields.contains(plan.getFieldName()))) {
            return false;
        }
        if (plan.getFilters() != null && !plan.getFilters().stream().allMatch(filter -> filter != null && filter.getFieldName() != null && availableFields.contains(filter.getFieldName()) && filter.getValue() != null)) {
            return false;
        }
        return plan.getFilters() != null && !plan.getFilters().isEmpty() || plan.getFilterField() == null || plan.getFilterField().isBlank() || availableFields.contains(plan.getFilterField());
    }
    /**
     * 生成只供界面解释计算过程的参数化 SQL 预览。
     *
     * @param plan 已按事件 Schema 校验的指标计划
     * @return 可阅读的计算计划和字段映射
     */
    private MetricCalculationPlanVo toCalculationPlan(MetricPlanDto plan, List<String> logIds) {
        String operation = plan.getOperation().trim().toUpperCase(Locale.ROOT);
        String aggregate = "COUNT".equals(operation) ? "COUNT(*)" : operation + "(JSON_VALUE(payload_json, '$." + plan.getFieldName() + "'))";
        StringBuilder query = new StringBuilder("SELECT ").append(aggregate).append(" AS metric_value\nFROM event_logs\nWHERE event_name = ?");
        if (logIds != null && !logIds.isEmpty()) {
            query.append("\n  AND log_id IN (:validLogIds)");
        }
        if (plan.getStartTime() != null && !plan.getStartTime().isBlank()) {
            query.append("\n  AND event_time >= ?");
        }
        if (plan.getEndTime() != null && !plan.getEndTime().isBlank()) {
            query.append("\n  AND event_time < ?");
        }
        if (plan.getFilters() != null && !plan.getFilters().isEmpty()) {
            for (MetricFilterDto filter : plan.getFilters()) {
                query.append("\n  AND JSON_VALUE(payload_json, '$.").append(filter.getFieldName()).append("') = ?");
            }
        } else if (plan.getFilterField() != null && !plan.getFilterField().isBlank()) {
            query.append("\n  AND JSON_VALUE(payload_json, '$.").append(plan.getFilterField()).append("') = ?");
        }
        String fieldMapping = "COUNT".equals(operation) ? "事件条数" : plan.getFieldName() + " → properties." + plan.getFieldName();
        return BeanConverter.toMetricCalculationPlanVo(plan.getMetricName(), plan.getEventName(), operation, plan.getFieldName(), fieldMapping, query.toString());
    }
    /**
     * 判断事件属性是否符合指标筛选条件。
     *
     * @param properties 事件属性
     * @param plan 指标计算计划
     * @return 符合条件时返回 true
     */
    private boolean matchesFilter(Map<String, Object> properties, MetricPlanDto plan) {
        if (plan.getFilters() != null && !plan.getFilters().isEmpty()) {
            for (MetricFilterDto filter : plan.getFilters()) {
                Object value = getFieldValue(properties, filter.getFieldName());
                if (value == null || !String.valueOf(value).equals(filter.getValue())) {
                    return false;
                }
            }
            return true;
        }
        if (plan.getFilterField() == null || plan.getFilterField().isBlank()) return true;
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
