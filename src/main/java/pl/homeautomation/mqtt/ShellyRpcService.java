package pl.homeautomation.mqtt;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import pl.homeautomation.persistence.RpcExchangeRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class ShellyRpcService {
    private final MessageChannel outbound;
    private final ObjectMapper mapper;
    private final RpcExchangeRepository repository;
    private final String rpcTopic;
    private final String source;
    private final String deviceId;
    private final int switchId;
    private final long timeoutMillis;
    private final AtomicLong ids = new AtomicLong(System.currentTimeMillis() * 1000);
    private final Map<Long, CompletableFuture<RpcResult>> pending = new ConcurrentHashMap<>();

    public ShellyRpcService(MessageChannel mqttOutboundChannel, ObjectMapper mapper,
                            RpcExchangeRepository repository,
                            @Value("${automation.shelly.topic-prefix}") String topicPrefix,
                            @Value("${automation.mqtt.client-id}") String source,
                            @Value("${automation.shelly.device-id}") String deviceId,
                            @Value("${automation.shelly.switch-id}") int switchId,
                            @Value("${automation.rpc.timeout:8s}") Duration timeout) {
        this.outbound = mqttOutboundChannel;
        this.mapper = mapper;
        this.repository = repository;
        this.rpcTopic = topicPrefix + "/rpc";
        this.source = source;
        this.deviceId = deviceId;
        this.switchId = switchId;
        this.timeoutMillis = timeout.toMillis();
    }

    public RpcCommand sendSwitchSet(boolean on) {
        return send("Switch.Set", mapper.createObjectNode().put("id", switchId).put("on", on));
    }

    public RpcCommand requestStatus() {
        return send("Switch.GetStatus", mapper.createObjectNode().put("id", switchId));
    }

    private RpcCommand send(String method, JsonNode params) {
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

        CompletableFuture<RpcResult> future = new CompletableFuture<>();
        pending.put(requestId, future);
        Instant requestedAt = Instant.now();
        repository.insert(requestId, deviceId, method, payload, requestedAt);

        try {
            boolean sent = outbound.send(MessageBuilder.withPayload(payload)
                .setHeader("mqtt_topic", rpcTopic)
                .setHeader("mqtt_qos", com.hivemq.client.mqtt.datatypes.MqttQos.AT_LEAST_ONCE)
                .build());
            if (!sent) {
                pending.remove(requestId);
                repository.complete(requestId, null, "PUBLISH_FAILED",
                    "Kanał MQTT nie przyjął wiadomości", Instant.now());
                future.completeExceptionally(new IllegalStateException("Publikacja MQTT nie powiodła się"));
            }
        } catch (RuntimeException ex) {
            pending.remove(requestId);
            repository.complete(requestId, null, "PUBLISH_FAILED", ex.getMessage(), Instant.now());
            future.completeExceptionally(ex);
            throw ex;
        }

        future.orTimeout(timeoutMillis, TimeUnit.MILLISECONDS).whenComplete((result, error) -> {
            pending.remove(requestId);
            if (error instanceof TimeoutException ||
                (error != null && error.getCause() instanceof TimeoutException)) {
                repository.complete(requestId, null, "TIMEOUT",
                    "Brak odpowiedzi Shelly przez " + timeoutMillis + " ms", Instant.now());
            }
        });
        return new RpcCommand(requestId, method, requestedAt,
            "Polecenie opublikowane; oczekiwanie na odpowiedź RPC.");
    }

    public void acceptResponse(String payload) {
        try {
            JsonNode response = mapper.readTree(payload);
            JsonNode idNode = response.get("id");
            if (idNode == null || !idNode.canConvertToLong()) return;
            long requestId = idNode.asLong();
            JsonNode error = response.get("error");
            boolean failed = error != null && !error.isNull();
            String errorText = failed ? error.toString() : null;
            repository.complete(requestId, payload, failed ? "ERROR" : "COMPLETED",
                                 errorText, Instant.now());
            CompletableFuture<RpcResult> future = pending.get(requestId);
            if (future != null) {
                future.complete(new RpcResult(requestId, failed ? "ERROR" : "COMPLETED",
                                               payload, errorText, Instant.now()));
            }
        } catch (Exception _) {
            // Ignore malformed messages or notifications on this topic.
        }
    }

    public RpcExchangeRepository.RpcExchange find(long requestId) {
        return repository.find(requestId).orElse(null);
    }

    public record RpcCommand(long requestId, String method, Instant requestedAt, String message) {}
    public record RpcResult(long requestId, String status, String response,
                            String error, Instant completedAt) {}
}
