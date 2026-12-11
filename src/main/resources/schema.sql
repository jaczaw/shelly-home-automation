CREATE TABLE IF NOT EXISTS device_state_history (
    id BIGSERIAL PRIMARY KEY,
    device_id VARCHAR(128) NOT NULL,
    component VARCHAR(64) NOT NULL,
    output BOOLEAN,
    online BOOLEAN,
    topic VARCHAR(512) NOT NULL,
    payload TEXT NOT NULL,
    observed_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_device_state_history_device_time
    ON device_state_history (device_id, observed_at DESC);

CREATE TABLE IF NOT EXISTS rpc_exchange (
    request_id BIGINT PRIMARY KEY,
    transport VARCHAR(16) NOT NULL DEFAULT 'MQTT',
    device_id VARCHAR(128) NOT NULL,
    method VARCHAR(128) NOT NULL,
    request_payload TEXT NOT NULL,
    response_payload TEXT,
    status VARCHAR(24) NOT NULL,
    error_message TEXT,
    requested_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ
);
ALTER TABLE rpc_exchange
    ADD COLUMN IF NOT EXISTS transport VARCHAR(16) NOT NULL DEFAULT 'MQTT';
CREATE INDEX IF NOT EXISTS idx_rpc_exchange_requested_at
    ON rpc_exchange (requested_at DESC);
