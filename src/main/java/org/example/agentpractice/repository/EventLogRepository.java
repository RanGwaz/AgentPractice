package org.example.agentpractice.repository;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.example.agentpractice.converter.BeanConverter;
import org.example.agentpractice.dto.EventLogParam;
import org.example.agentpractice.po.EventLogPo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Repository
public class EventLogRepository {
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 查询数据库中已经存在的日志标识。
     * @param logIds 待查询的日志标识列表
     * @return 已存在的日志标识集合
     */
    public Set<String> findExistingIds(List<String> logIds) {
        if (logIds.isEmpty()) {
            return Set.of();
        }
        String parameters = String.join(",", Collections.nCopies(logIds.size(), "?"));
        String sql = "SELECT log_id FROM event_logs WHERE log_id IN (" + parameters + ")";
        return Set.copyOf(jdbcTemplate.queryForList(sql, String.class, logIds.toArray()));
    }
    /**
     * 查询数据库中已有的事件编码。
     * @return 去重后的事件编码
     */
    public List<String> findEventNames() {
        return jdbcTemplate.queryForList("SELECT DISTINCT event_name FROM event_logs ORDER BY event_name", String.class);
    }
    /**
     * 查询事件最近一条日志中的属性名。
     * @param eventName 事件编码
     * @return 属性名列表
     */
    public List<String> findPropertyNames(String eventName) {
        List<String> payloads = jdbcTemplate.queryForList("SELECT payload_json FROM event_logs WHERE event_name = ? ORDER BY event_time DESC LIMIT 1", String.class, eventName);
        if (payloads.isEmpty()) {
            return List.of();
        }
        return readProperties(payloads.get(0)).keySet().stream().toList();
    }
    /**
     * 使用批处理和唯一日志标识实现幂等写入。
     * @param eventLogs 已校验并脱敏的日志
     * @return 本批次实际新增的日志标识
     */
    @Transactional
    public Set<String> saveBatch(List<EventLogParam> eventLogs) {
        if (eventLogs.isEmpty()) {
            return Set.of();
        }
        String sql = "INSERT IGNORE INTO event_logs (log_id, event_name, event_time, payload_json) VALUES (?, ?, ?, ?)";
        int[] results = jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement statement, int index) throws SQLException {
                EventLogParam eventLog = eventLogs.get(index);
                statement.setString(1, eventLog.getLogId());
                statement.setString(2, eventLog.getEventName());
                statement.setTimestamp(3, Timestamp.from(OffsetDateTime.parse(eventLog.getEventTime()).toInstant()));
                try {
                    statement.setString(4, objectMapper.writeValueAsString(eventLog.getProperties()));
                } catch (RuntimeException exception) {
                    throw new SQLException("事件属性序列化失败");
                }
            }
            @Override
            public int getBatchSize() {
                return eventLogs.size();
            }
        });
        Set<String> insertedIds = new HashSet<>();
        for (int index = 0; index < results.length; index++) {
            if (results[index] > 0 || results[index] == Statement.SUCCESS_NO_INFO) {
                insertedIds.add(eventLogs.get(index).getLogId());
            }
        }
        return insertedIds;
    }
    /**
     * 按事件名和可选时间范围查询日志。
     * @param eventName 事件名称
     * @param startTime 包含的起始时间
     * @param endTime 不包含的结束时间
     * @return 匹配的日志 PO 列表
     */
    public List<EventLogPo> findLogs(String eventName, Instant startTime, Instant endTime) {
        return findLogs(eventName, startTime, endTime, List.of());
    }
    /**
     * 按事件、时间范围和指定日志编号查询日志。
     * @param eventName 事件编码
     * @param startTime 包含的起始时间
     * @param endTime 不包含的结束时间
     * @param logIds 当前工作流的日志编号，可为空
     * @return 匹配的日志 PO 列表
     */
    public List<EventLogPo> findLogs(String eventName, Instant startTime, Instant endTime, List<String> logIds) {
        StringBuilder sql = new StringBuilder("SELECT log_id, event_name, event_time, payload_json FROM event_logs WHERE event_name = ?");
        List<Object> parameters = new ArrayList<>();
        parameters.add(eventName);
        if (startTime != null) {
            sql.append(" AND event_time >= ?");
            parameters.add(Timestamp.from(startTime));
        }
        if (endTime != null) {
            sql.append(" AND event_time < ?");
            parameters.add(Timestamp.from(endTime));
        }
        if (logIds != null && !logIds.isEmpty()) {
            sql.append(" AND log_id IN (").append(String.join(",", Collections.nCopies(logIds.size(), "?"))).append(")");
            parameters.addAll(logIds);
        }
        return jdbcTemplate.query(sql.toString(), (resultSet, rowNumber) -> BeanConverter.toEventLogPo(resultSet.getString("log_id"), resultSet.getString("event_name"), resultSet.getTimestamp("event_time").toInstant(), resultSet.getString("payload_json")), parameters.toArray());
    }
    /**
     * 将日志属性 JSON 反序列化为属性映射。
     * @param payloadJson 已存储的属性 JSON
     * @return 事件属性映射
     */
    public Map<String, Object> readProperties(String payloadJson) {
        try {
            return objectMapper.readValue(payloadJson, new TypeReference<Map<String, Object>>() { });
        } catch (RuntimeException exception) {
            throw new IllegalStateException("已存储的事件格式无法读取");
        }
    }
}
