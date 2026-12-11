package pl.homeautomation.events;

import jakarta.annotation.PreDestroy;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import pl.homeautomation.persistence.RpcExchangeRepository.RpcExchange;
import pl.homeautomation.service.ShellyStateService.ShellySnapshot;
import pl.homeautomation.websocket.ShellyWebSocketTransport.ConnectionState;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Publikuje zmiany stanu do klientów panelu przez Server-Sent Events.
 *
 * <p>Każdy subskrybent otrzymuje natychmiast aktualny snapshot i stan
 * połączenia WebSocket, a następnie zdarzenia {@code state}, {@code rpc}
 * i {@code ws}. Heartbeat co 15 sekund utrzymuje połączenie przez proxy.</p>
 */
@Component
public class ShellyEventPublisher {
    private static final long HEARTBEAT_SECONDS = 15;

    private final Set<SseEmitter> emitters = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "shelly-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    public ShellyEventPublisher() {
        heartbeat.scheduleAtFixedRate(this::sendHeartbeat,
            HEARTBEAT_SECONDS, HEARTBEAT_SECONDS, TimeUnit.SECONDS);
    }

    public SseEmitter subscribe(ShellySnapshot snapshot, ConnectionState connectionState) {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> {
            emitters.remove(emitter);
            emitter.complete();
        });
        emitter.onError(_ -> emitters.remove(emitter));

        send(emitter, "state", snapshot);
        send(emitter, "ws", connectionState);
        return emitter;
    }

    public void publishSnapshot(ShellySnapshot snapshot) {
        publish("state", snapshot);
    }

    public void publishRpcExchange(RpcExchange exchange) {
        publish("rpc", exchange);
    }

    public void publishWebSocketState(ConnectionState state) {
        publish("ws", state);
    }

    private void publish(String event, Object data) {
        if (emitters.isEmpty()) {
            return;
        }

        emitters.forEach(emitter -> send(emitter, event, data));
    }

    private void send(SseEmitter emitter, String event, Object data) {
        send(emitter, event, data, MediaType.APPLICATION_JSON);
    }

    private void send(SseEmitter emitter, String event, Object data, MediaType mediaType) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data, mediaType));
        } catch (Exception ex) {
            drop(emitter);
        }
    }

    private void sendHeartbeat() {
        emitters.forEach(emitter -> {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (Exception ex) {
                drop(emitter);
            }
        });
    }

    private void drop(SseEmitter emitter) {
        emitters.remove(emitter);
        try {
            emitter.complete();
        } catch (Exception _) {
            // Emiter mógł już zostać zamknięty przez kontener.
        }
    }

    @PreDestroy
    public void close() {
        heartbeat.shutdownNow();
        emitters.forEach(emitter -> {
            try {
                emitter.complete();
            } catch (Exception _) {
                // Ignorujemy błędy zamykania już zakończonych emiterów.
            }
        });
        emitters.clear();
    }
}
