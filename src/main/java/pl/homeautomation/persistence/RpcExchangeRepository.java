package pl.homeautomation.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;

@Repository
public class RpcExchangeRepository {
    private final JdbcClient jdbcClient;
    public RpcExchangeRepository(JdbcClient jdbcClient) { this.jdbcClient = jdbcClient; }

    public void insert(long requestId, String deviceId, String method,
                       String requestPayload, Instant requestedAt) {
        jdbcClient.sql("""
            INSERT INTO rpc_exchange
              (request_id, device_id, method, request_payload, status, requested_at)
            VALUES (:requestId, :deviceId, :method, :requestPayload, 'PENDING', :requestedAt)
            """)
            .param("requestId", requestId)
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
            SELECT request_id, device_id, method, request_payload, response_payload,
                   status, error_message, requested_at, completed_at
            FROM rpc_exchange WHERE request_id = :requestId
            """)
            .param("requestId", requestId)
            .query((rs, rowNum) -> new RpcExchange(
                rs.getLong("request_id"), rs.getString("device_id"), rs.getString("method"),
                rs.getString("request_payload"), rs.getString("response_payload"),
                rs.getString("status"), rs.getString("error_message"),
                rs.getTimestamp("requested_at").toInstant(),
                rs.getTimestamp("completed_at") == null ? null :
                    rs.getTimestamp("completed_at").toInstant()))
            .optional();
    }

    public record RpcExchange(long requestId, String deviceId, String method,
                              String requestPayload, String responsePayload,
                              String status, String errorMessage,
                              Instant requestedAt, Instant completedAt) {}
}
