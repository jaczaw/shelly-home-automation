package pl.homeautomation.rpc;

import org.springframework.stereotype.Service;
import pl.homeautomation.config.RpcProperties;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.events.ShellyEventPublisher;
import pl.homeautomation.persistence.RpcExchangeRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.Map;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class RpcCorrelationService {
    private final ObjectMapper mapper;
    private final RpcExchangeRepository repository;
    private final ShellyEventPublisher events;
    private final String deviceId;
    private final long timeoutMillis;
    private final AtomicLong ids = new AtomicLong(System.currentTimeMillis() * 1000);
    private final Map<Long, CompletableFuture<RpcResult>> pending = new ConcurrentHashMap<>();

    public RpcCorrelationService(ObjectMapper mapper, RpcExchangeRepository repository,
                                 ShellyEventPublisher events, RpcProperties rpc,
                                 ShellyProperties shelly) {
        this.mapper = mapper;
        this.repository = repository;
        this.events = events;
        this.deviceId = shelly.deviceId();
        this.timeoutMillis = rpc.timeout().toMillis();
    }

    public PreparedRpc prepare(String transport, String method, JsonNode params, String source) {
        long requestId = ids.incrementAndGet();
        ObjectNode request = mapper.createObjectNode()
            .put("id", requestId).put("src", source).put("method", method);
        request.set("params", params);

        final String payload;
        try {
            payload = mapper.writeValueAsString(request);
        } catch (Exception ex) {
            throw new IllegalStateException("Nie można zserializować żądania RPC", ex);
        }

        Instant requestedAt = Instant.now();
        repository.insert(requestId, transport, deviceId, method, payload, requestedAt);
        publishExchange(requestId);

        CompletableFuture<RpcResult> future = new CompletableFuture<>();
        pending.put(requestId, future);
        future.orTimeout(timeoutMillis, TimeUnit.MILLISECONDS).whenComplete((result, error) -> {
            pending.remove(requestId);
            if (error instanceof TimeoutException ||
                (error != null && error.getCause() instanceof TimeoutException)) {
                repository.complete(requestId, null, "TIMEOUT",
                    "Brak odpowiedzi Shelly przez " + timeoutMillis + " ms", Instant.now());
                publishExchange(requestId);
            }
        });

        return new PreparedRpc(requestId, method, payload, requestedAt, future);
    }

    public void fail(long requestId, String status, String errorMessage) {
        CompletableFuture<RpcResult> future = pending.remove(requestId);
        repository.complete(requestId, null, status, errorMessage, Instant.now());
        publishExchange(requestId);
        if (future != null) {
            future.completeExceptionally(new RpcSendException(status, errorMessage));
        }
    }

    /**
     * Przetwarza ramkę odpowiedzi RPC. Zwraca true, jeśli ramka została dopasowana
     * do oczekującego żądania; false oznacza powiadomienie lub nieznaną ramkę.
     */
    public boolean acceptResponse(String payload) {
        try {
            JsonNode response = mapper.readTree(payload);
            JsonNode idNode = response.get("id");
            if (idNode == null || !idNode.canConvertToLong()) return false;

            long requestId = idNode.asLong();
            JsonNode error = response.get("error");
            boolean failed = error != null && !error.isNull();
            String errorText = failed ? error.toString() : null;
            Instant completedAt = Instant.now();

            CompletableFuture<RpcResult> future = pending.get(requestId);
            repository.complete(requestId, payload, failed ? "ERROR" : "COMPLETED",
                errorText, completedAt);
            publishExchange(requestId);
            if (future == null) return false;

            future.complete(new RpcResult(requestId, failed ? "ERROR" : "COMPLETED",
                payload, errorText, completedAt));
            return true;
        } catch (Exception _) {
            return false;
        }
    }

    public RpcExchangeRepository.RpcExchange find(long requestId) {
        return repository.find(requestId).orElse(null);
    }

    public List<RpcExchangeRepository.RpcExchange> findRecentForExport(int limit) {
        return repository.findRecentForExport(limit);
    }

    public long timeoutMillis() {
        return timeoutMillis;
    }

    private void publishExchange(long requestId) {
        repository.find(requestId).ifPresent(events::publishRpcExchange);
    }

    public record PreparedRpc(long requestId, String method, String payload,
                              Instant requestedAt, CompletableFuture<RpcResult> future) {
    }
}
