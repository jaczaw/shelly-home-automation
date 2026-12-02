package pl.homeautomation.persistence;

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

    public record StateHistoryEntry(long id, String deviceId, String component,
                                    Boolean output, Boolean online, String topic,
                                    String payload, Instant observedAt) {}
}
