package pl.homeautomation.websocket;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import pl.homeautomation.config.RpcProperties;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.events.ShellyEventPublisher;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

@Component
public class JdkShellyWebSocketTransport implements ShellyWebSocketTransport {
    private static final Logger log = LoggerFactory.getLogger(JdkShellyWebSocketTransport.class);

    private final URI uri;
    private final Duration connectTimeout;
    private final HttpClient httpClient;
    private final ShellyEventPublisher events;
    private final ScheduledExecutorService scheduler;
    private final AtomicReference<WebSocket> socket = new AtomicReference<>();
    private final AtomicReference<ConnectionState> state;
    private final AtomicReference<Consumer<String>> messageHandler = new AtomicReference<>();
    private final AtomicReference<Runnable> connectedHandler = new AtomicReference<>();
    private final Object connectionLock = new Object();
    private final Object sendLock = new Object();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicBoolean reconnectPending = new AtomicBoolean();
    private final AtomicInteger reconnectAttempt = new AtomicInteger();

    private CompletableFuture<WebSocket> connectFuture;
    private CompletableFuture<WebSocket> sendChain = CompletableFuture.completedFuture(null);

    public JdkShellyWebSocketTransport(ShellyProperties shelly, RpcProperties rpc,
                                       ShellyEventPublisher events) {
        this.uri = URI.create(resolveUrl(shelly));
        this.connectTimeout = rpc.timeout();
        this.events = events;
        this.httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        this.state = new AtomicReference<>(new ConnectionState(false, uri.toString(), null));
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "shelly-ws-reconnect");
            thread.setDaemon(true);
            return thread;
        });
        events.publishWebSocketState(state.get());
    }

    private void updateState(ConnectionState newState) {
        state.set(newState);
        events.publishWebSocketState(newState);
    }

    @Override
    public void setMessageHandler(Consumer<String> handler) {
        messageHandler.set(handler);
    }

    @Override
    public void setConnectedHandler(Runnable handler) {
        connectedHandler.set(handler);
    }

    @Override
    public CompletableFuture<Void> send(String payload) {
        return ensureConnected().thenCompose(webSocket -> enqueueSend(webSocket, payload));
    }

    @Override
    public ConnectionState state() {
        return state.get();
    }

    /**
     * Utrzymuje kanał WebSocket aktywny od startu aplikacji, aby powiadomienia
     * {@code NotifyStatus}/{@code NotifyEvent} docierały bez oczekiwania na
     * pierwsze polecenie użytkownika.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void connectOnStartup() {
        ensureConnected().whenComplete((webSocket, error) -> {
            if (error != null) {
                log.debug("Nie udało się otworzyć WebSocket przy starcie: {}", rootMessage(error));
            }
        });
    }

    @PreDestroy
    @Override
    public void close() {
        closed.set(true);
        scheduler.shutdownNow();
        WebSocket current = socket.getAndSet(null);
        if (current != null) {
            current.abort();
        }
        httpClient.close();
        updateState(new ConnectionState(false, uri.toString(), "Zamknięto klienta WebSocket"));
    }

    private CompletableFuture<WebSocket> ensureConnected() {
        synchronized (connectionLock) {
            if (closed.get()) {
                return CompletableFuture.failedFuture(
                    new IllegalStateException("Klient WebSocket został zamknięty"));
            }

            WebSocket current = socket.get();
            if (current != null) {
                return CompletableFuture.completedFuture(current);
            }
            if (connectFuture != null && !connectFuture.isDone()) {
                return connectFuture;
            }

            connectFuture = httpClient.newWebSocketBuilder()
                .connectTimeout(connectTimeout)
                .buildAsync(uri, new Listener())
                .thenApply(webSocket -> {
                    socket.set(webSocket);
                    reconnectAttempt.set(0);
                    updateState(new ConnectionState(true, uri.toString(), null));
                    Runnable handler = connectedHandler.get();
                    if (handler != null) {
                        try {
                            handler.run();
                        } catch (RuntimeException ex) {
                            log.warn("Błąd akcji po połączeniu WebSocket", ex);
                        }
                    }
                    return webSocket;
                })
                .whenComplete((webSocket, error) -> {
                    if (error != null) {
                        updateState(new ConnectionState(false, uri.toString(), rootMessage(error)));
                        scheduleReconnect();
                    }
                });

            return connectFuture;
        }
    }

    private CompletableFuture<Void> enqueueSend(WebSocket webSocket, String payload) {
        synchronized (sendLock) {
            CompletableFuture<WebSocket> next = sendChain
                .handle((ignored, error) -> null)
                .thenCompose(ignored -> webSocket.sendText(payload, true));
            sendChain = next;
            return next.thenApply(ignored -> null);
        }
    }

    private void resetSendChain() {
        synchronized (sendLock) {
            sendChain = CompletableFuture.completedFuture(null);
        }
    }

    private void scheduleReconnect() {
        if (closed.get()) {
            return;
        }
        if (!reconnectPending.compareAndSet(false, true)) {
            return;
        }

        int attempt = reconnectAttempt.incrementAndGet();
        long delaySeconds = Math.min(30, 1L << Math.min(attempt, 5));
        scheduler.schedule(() -> {
            reconnectPending.set(false);
            if (closed.get()) {
                return;
            }
            ensureConnected().whenComplete((webSocket, error) -> {
                if (error != null && !closed.get()) {
                    scheduleReconnect();
                }
            });
        }, delaySeconds, TimeUnit.SECONDS);
    }

    private static String resolveUrl(ShellyProperties shelly) {
        String configured = shelly.websocketUrl();
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }

        String base = shelly.httpBaseUrl().replaceFirst("^http", "ws");
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base.endsWith("/rpc") ? base : base + "/rpc";
    }

    private static String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message != null ? message : current.getClass().getSimpleName();
    }

    private final class Listener implements WebSocket.Listener {
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public void onOpen(WebSocket webSocket) {
            updateState(new ConnectionState(true, uri.toString(), null));
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                String message = buffer.toString();
                buffer.setLength(0);
                Consumer<String> handler = messageHandler.get();
                if (handler != null) {
                    try {
                        handler.accept(message);
                    } catch (RuntimeException ex) {
                        log.warn("Błąd obsługi ramki WebSocket", ex);
                    }
                }
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            socket.compareAndSet(webSocket, null);
            resetSendChain();
            updateState(new ConnectionState(false, uri.toString(),
                "Zamknięto połączenie: " + statusCode + " " + reason));
            scheduleReconnect();
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            socket.compareAndSet(webSocket, null);
            resetSendChain();
            updateState(new ConnectionState(false, uri.toString(), rootMessage(error)));
            scheduleReconnect();
        }
    }
}
