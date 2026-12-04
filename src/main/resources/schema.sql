CREATE TABLE IF NOT EXISTS event_logs (
    log_id VARCHAR(128) PRIMARY KEY,
    event_name VARCHAR(256) NOT NULL,
    event_time TIMESTAMP WITH TIME ZONE NOT NULL,
    payload_json CLOB NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_event_logs_name_time ON event_logs(event_name, event_time);

CREATE TABLE IF NOT EXISTS event_schemas (
    event_code VARCHAR(256) PRIMARY KEY,
    event_name VARCHAR(256) NOT NULL,
    schema_json CLOB NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
