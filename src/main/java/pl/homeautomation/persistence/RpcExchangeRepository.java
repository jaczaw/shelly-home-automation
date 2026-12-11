package pl.homeautomation.persistence;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.List;

@Repository
public class RpcExchangeRepository {
    private final JdbcClient jdbcClient;
    public RpcExchangeRepository(JdbcClient jdbcClient) { this.jdbcClient = jdbcClient; }

    public void insert(long requestId, String transport, String deviceId, String method,
                       String requestPayload, Instant requestedAt) {
        jdbcClient.sql("""
            INSERT INTO rpc_exchange
              (request_id, transport, device_id, method, request_payload, status, requested_at)
            VALUES (:requestId, :transport, :deviceId, :method, :requestPayload, 'PENDING', :requestedAt)
            """)
            .param("requestId", requestId)
            .param("transport", transport)
            .param("deviceId", deviceId)
            .param("method", method)
            .param("requestPayload", requestPayload)
            .param("requestedAt", Timestamp.from(requestedAt))
            .update();
    }

    public void complete(long requestId, String responsePayload, String status,
                         String errorMessage, Instant completedAt) {
        jdbcClient.sql("""
            UPDATE rpc_exchange
            SET response_payload = :responsePayload, status = :status,
                error_message = :errorMessage, completed_at = :completedAt
            WHERE request_id = :requestId
            """)
            .param("responsePayload", responsePayload)
            .param("status", status)
            .param("errorMessage", errorMessage)
            .param("completedAt", Timestamp.from(completedAt))
            .param("requestId", requestId)
            .update();
    }

    public Optional<RpcExchange> find(long requestId) {
        return jdbcClient.sql("""
            SELECT request_id, transport, device_id, method, request_payload, response_payload,
                   status, error_message, requested_at, completed_at
            FROM rpc_exchange WHERE request_id = :requestId
            """)
            .param("requestId", requestId)
            .query((rs, rowNum) -> new RpcExchange(
                rs.getLong("request_id"), rs.getString("transport"), rs.getString("device_id"),
                rs.getString("method"), rs.getString("request_payload"),
                rs.getString("response_payload"), rs.getString("status"),
                rs.getString("error_message"), rs.getTimestamp("requested_at").toInstant(),
                rs.getTimestamp("completed_at") == null ? null :
                    rs.getTimestamp("completed_at").toInstant()))
            .optional();
    }

    public List<RpcExchange> findRecentForExport(int limit) {
        return jdbcClient.sql("""
            SELECT request_id, transport, device_id, method, request_payload, response_payload,
                   status, error_message, requested_at, completed_at
            FROM rpc_exchange
            ORDER BY requested_at DESC, request_id DESC
            LIMIT :limit
            """)
            .param("limit", Math.max(1, Math.min(limit, 10000)))
            .query((rs, rowNum) -> new RpcExchange(
                rs.getLong("request_id"), rs.getString("transport"), rs.getString("device_id"),
                rs.getString("method"), rs.getString("request_payload"),
                rs.getString("response_payload"), rs.getString("status"),
                rs.getString("error_message"), rs.getTimestamp("requested_at").toInstant(),
                rs.getTimestamp("completed_at") == null ? null :
                    rs.getTimestamp("completed_at").toInstant()))
            .list();
    }

    @Schema(name = "RpcExchange", description = "Zapis wymiany RPC z urządzeniem")
    public record RpcExchange(
        @Schema(description = "Identyfikator żądania RPC", example = "1760000000000001")
        long requestId,
        @Schema(description = "Transport", example = "WEBSOCKET",
            allowableValues = {"MQTT", "WEBSOCKET"}) String transport,
        @Schema(description = "Identyfikator urządzenia", example = "shelly1mini-a1b2c3d4e5f6")
        String deviceId,
        @Schema(description = "Metoda RPC", example = "Switch.Set") String method,
        @Schema(description = "Payload żądania") String requestPayload,
        @Schema(description = "Payload odpowiedzi") String responsePayload,
        @Schema(description = "Status wymiany", example = "COMPLETED",
            allowableValues = {"PENDING", "COMPLETED", "ERROR", "TIMEOUT",
                "PUBLISH_FAILED", "SEND_FAILED"}) String status,
        @Schema(description = "Opis błędu") String errorMessage,
        @Schema(description = "Czas wysłania żądania", example = "2026-12-11T10:15:30Z")
        Instant requestedAt,
        @Schema(description = "Czas zakończenia wymiany", example = "2026-12-11T10:15:30Z")
        Instant completedAt) {}
}
