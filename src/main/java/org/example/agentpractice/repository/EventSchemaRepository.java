package org.example.agentpractice.repository;

import java.time.OffsetDateTime;
import java.util.List;
import org.example.agentpractice.converter.BeanConverter;
import org.example.agentpractice.dto.EventDesignDto;
import org.example.agentpractice.dto.EventFieldDto;
import org.example.agentpractice.po.EventSchemaPo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Repository
public class EventSchemaRepository {
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 保存阶段一生成的字段 Schema，供日志接收阶段动态校验。
     *
     * @param design 已校验的点位设计
     */
    @Transactional
    public void save(EventDesignDto design) {
        EventSchemaPo schema = BeanConverter.toEventSchemaPo(design, objectMapper);
        jdbcTemplate.update("MERGE INTO event_schemas (event_code, event_name, schema_json, updated_at) KEY(event_code) VALUES (?, ?, ?, ?)", schema.getEventCode(), schema.getEventName(), schema.getSchemaJson(), OffsetDateTime.now());
    }

    /**
     * 按事件编码读取已保存的动态字段定义。
     *
     * @param eventCode 稳定的事件编码
     * @return 事件字段定义；不存在时返回空列表
     */
    public List<EventFieldDto> findFields(String eventCode) {
        EventDesignDto design = findDesign(eventCode);
        return design == null ? List.of() : BeanConverter.toEventFields(design.getEventFields());
    }

    /**
     * 按事件编码读取阶段一登记的完整事件设计。
     *
     * @param eventCode 稳定的事件编码
     * @return 完整事件设计；不存在时返回 null
     */
    public EventDesignDto findDesign(String eventCode) {
        List<String> schemaJson = jdbcTemplate.queryForList("SELECT schema_json FROM event_schemas WHERE event_code = ?", String.class, eventCode);
        if (schemaJson.isEmpty()) {
            return null;
        }
        return BeanConverter.toEventSchemaDesign(schemaJson.get(0), objectMapper);
    }

    /**
     * 查询数据库中已登记的事件编码。
     *
     * @return 事件编码列表
     */
    public List<String> findEventCodes() {
        return jdbcTemplate.queryForList("SELECT event_code FROM event_schemas ORDER BY event_code", String.class);
    }

    /**
     * 判断事件设计是否已登记。
     *
     * @param eventCode 稳定的事件编码
     * @return 存在时返回 true
     */
    public boolean exists(String eventCode) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM event_schemas WHERE event_code = ?", Integer.class, eventCode);
        return count != null && count > 0;
    }
}
