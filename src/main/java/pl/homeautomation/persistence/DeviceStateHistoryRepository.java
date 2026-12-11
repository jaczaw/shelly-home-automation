package pl.homeautomation.persistence;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class DeviceStateHistoryRepository {
    private final JdbcClient jdbcClient;
    public DeviceStateHistoryRepository(JdbcClient jdbcClient) { this.jdbcClient = jdbcClient; }

    public void append(String deviceId, String component, Boolean output, Boolean online,
                       String topic, String payload, Instant observedAt) {
        jdbcClient.sql("""
            INSERT INTO device_state_history
              (device_id, component, output, online, topic, payload, observed_at)
            VALUES (:deviceId, :component, :output, :online, :topic, :payload, :observedAt)
            """)
            .param("deviceId", deviceId)
            .param("component", component)
            .param("output", output)
            .param("online", online)
            .param("topic", topic)
            .param("payload", payload)
            .param("observedAt", Timestamp.from(observedAt))
            .update();
    }

    public List<StateHistoryEntry> findRecent(String deviceId, int limit) {
        return jdbcClient.sql("""
            SELECT id, device_id, component, output, online, topic, payload, observed_at
            FROM device_state_history
            WHERE device_id = :deviceId
            ORDER BY observed_at DESC, id DESC
            LIMIT :limit
            """)
            .param("deviceId", deviceId)
            .param("limit", Math.max(1, Math.min(limit, 1000)))
            .query((rs, rowNum) -> new StateHistoryEntry(
                rs.getLong("id"), rs.getString("device_id"), rs.getString("component"),
                (Boolean) rs.getObject("output"), (Boolean) rs.getObject("online"),
                rs.getString("topic"), rs.getString("payload"),
                rs.getTimestamp("observed_at").toInstant()))
            .list();
    }

    public List<StateHistoryEntry> findRecentForExport(String deviceId, int limit) {
        return findRecent(deviceId, Math.min(limit, 10000));
    }

    public List<AvailabilityEvent> findAvailabilityEvents(String deviceId, Instant from, Instant to) {
        return jdbcClient.sql("""
            SELECT observed_at, online
            FROM device_state_history
            WHERE device_id = :deviceId
              AND online IS NOT NULL
              AND observed_at <= :to
              AND (observed_at >= :from OR observed_at = (
                  SELECT MAX(previous.observed_at)
                  FROM device_state_history previous
                  WHERE previous.device_id = :deviceId
                    AND previous.online IS NOT NULL
                    AND previous.observed_at < :from
              ))
            ORDER BY observed_at ASC, id ASC
            """)
            .param("deviceId", deviceId)
            .param("from", Timestamp.from(from))
            .param("to", Timestamp.from(to))
            .query((rs, rowNum) -> new AvailabilityEvent(
                rs.getTimestamp("observed_at").toInstant(),
                (Boolean) rs.getObject("online")))
            .list();
    }

    public record AvailabilityEvent(Instant observedAt, Boolean online) {}

    @Schema(name = "StateHistoryEntry", description = "Wpis historii stanu urządzenia")
    public record StateHistoryEntry(
        @Schema(description = "Identyfikator wpisu", example = "42") long id,
        @Schema(description = "Identyfikator urządzenia", example = "shelly1mini-a1b2c3d4e5f6")
        String deviceId,
        @Schema(description = "Komponent Shelly", example = "switch:0") String component,
        @Schema(description = "Stan wyjścia przekaźnika") Boolean output,
        @Schema(description = "Dostępność urządzenia w MQTT") Boolean online,
        @Schema(description = "Topic źródłowy lub `websocket`", example = "events/rpc")
        String topic,
        @Schema(description = "Surowy payload JSON") String payload,
        @Schema(description = "Czas obserwacji", example = "2026-12-11T10:15:30Z")
        Instant observedAt) {}
}
