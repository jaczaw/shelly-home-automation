package pl.homeautomation.websocket;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public interface ShellyWebSocketTransport {

    void setMessageHandler(Consumer<String> handler);

    void setConnectedHandler(Runnable handler);

    CompletableFuture<Void> send(String payload);

    ConnectionState state();

    void close();

    @Schema(name = "WebSocketConnectionState", description = "Stan połączenia WebSocket z Shelly")
    record ConnectionState(
        @Schema(description = "Czy połączenie jest aktywne", example = "true") boolean connected,
        @Schema(description = "Adres endpointu WebSocket", example = "ws://192.168.1.50/rpc")
        String url,
        @Schema(description = "Ostatni błąd połączenia") String lastError) {
    }
}
