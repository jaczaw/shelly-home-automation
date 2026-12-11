package pl.homeautomation.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pl.homeautomation.config.MqttProperties;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.rpc.RpcCorrelationService;
import pl.homeautomation.rpc.RpcResult;
import pl.homeautomation.rpc.RpcTimeoutException;
import pl.homeautomation.service.ShellyStateService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class ShellyWebSocketRpcService {
    private static final Logger log = LoggerFactory.getLogger(ShellyWebSocketRpcService.class);

    private final ShellyWebSocketTransport transport;
    private final RpcCorrelationService correlation;
    private final ShellyStateService stateService;
    private final ObjectMapper mapper;
    private final String source;
    private final int switchId;
    private final AtomicLong bootstrapIds = new AtomicLong();

    public ShellyWebSocketRpcService(ShellyWebSocketTransport transport,
                                     RpcCorrelationService correlation,
                                     ShellyStateService stateService,
                                     ObjectMapper mapper,
                                     MqttProperties mqtt,
                                     ShellyProperties shelly) {
        this.transport = transport;
        this.correlation = correlation;
        this.stateService = stateService;
        this.mapper = mapper;
        this.source = mqtt.clientId();
        this.switchId = shelly.switchId();

        transport.setMessageHandler(this::onMessage);
        transport.setConnectedHandler(this::onConnected);
    }

    public RpcResult sendSwitchSet(boolean on) {
        return sendAndAwait("Switch.Set",
            mapper.createObjectNode().put("id", switchId).put("on", on));
    }

    public RpcResult requestStatus() {
        return sendAndAwait("Switch.GetStatus", mapper.createObjectNode().put("id", switchId));
    }

    public ShellyWebSocketTransport.ConnectionState connectionState() {
        return transport.state();
    }

    private RpcResult sendAndAwait(String method, JsonNode params) {
        RpcCorrelationService.PreparedRpc prepared =
            correlation.prepare("WEBSOCKET", method, params, source);

        transport.send(prepared.payload()).whenComplete((ignored, error) -> {
            if (error != null) {
                correlation.fail(prepared.requestId(), "SEND_FAILED", rootMessage(error));
            }
        });

        try {
            return prepared.future().join();
        } catch (CompletionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof TimeoutException) {
                throw new RpcTimeoutException(
                    "Brak odpowiedzi Shelly przez " + correlation.timeoutMillis() + " ms", cause);
            }
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("Błąd oczekiwania na odpowiedź RPC", cause);
        }
    }

    private void onMessage(String payload) {
        boolean matched = correlation.acceptResponse(payload);
        if (!matched) {
            stateService.acceptWebSocketMessage(payload);
        }
    }

    /**
     * Pierwsza ramka z poprawnym src uruchamia powiadomienia w kanale WebSocket Shelly.
     * Odpowiedź nie jest korelowana z żądaniem użytkownika — trafia tylko do stanu.
     */
    private void onConnected() {
        ObjectNode request = mapper.createObjectNode()
            .put("id", bootstrapIds.decrementAndGet())
            .put("src", source)
            .put("method", "Switch.GetStatus");
        request.set("params", mapper.createObjectNode().put("id", switchId));

        try {
            transport.send(mapper.writeValueAsString(request))
                .exceptionally(error -> {
                    log.debug("Nie udało się wysłać początkowej ramki WebSocket", error);
                    return null;
                });
        } catch (Exception ex) {
            log.debug("Nie udało się zbudować początkowej ramki WebSocket", ex);
        }
    }

    private static String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message != null ? message : current.getClass().getSimpleName();
    }
}
