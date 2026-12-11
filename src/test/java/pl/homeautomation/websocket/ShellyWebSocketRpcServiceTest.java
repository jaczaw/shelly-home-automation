package pl.homeautomation.websocket;

import org.junit.jupiter.api.Test;
import pl.homeautomation.config.MqttProperties;
import pl.homeautomation.config.RpcProperties;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.events.ShellyEventPublisher;
import pl.homeautomation.persistence.RpcExchangeRepository;
import pl.homeautomation.rpc.RpcCorrelationService;
import pl.homeautomation.rpc.RpcResult;
import pl.homeautomation.rpc.RpcSendException;
import pl.homeautomation.rpc.RpcTimeoutException;
import pl.homeautomation.service.ShellyStateService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ShellyWebSocketRpcServiceTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final ShellyProperties shelly = new ShellyProperties(
        "shelly-test", "shelly-test", 0, "http://localhost", "ws://localhost/rpc");
    private final MqttProperties mqtt = new MqttProperties(
        "localhost", 1883, "test-src", "", "", 1);
    private final RpcExchangeRepository repository = mock(RpcExchangeRepository.class);
    private final ShellyStateService stateService = mock(ShellyStateService.class);

    @Test
    void shouldSendSwitchSetAndCompleteExchange() {
        var transport = new FakeTransport();
        var service = service(transport, Duration.ofSeconds(2));
        transport.sender = payload -> {
            transport.messageHandler.accept(responseFor(payload, "{\"was_on\":true}"));
            return CompletableFuture.completedFuture(null);
        };

        RpcResult result = service.sendSwitchSet(true);

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.response()).contains("was_on");
        JsonNode frame = read(transport.sent.getFirst());
        assertThat(frame.get("src").asText()).isEqualTo("test-src");
        assertThat(frame.get("method").asText()).isEqualTo("Switch.Set");
        assertThat(frame.get("params").get("id").asInt()).isZero();
        assertThat(frame.get("params").get("on").asBoolean()).isTrue();
        verify(repository).insert(anyLong(), eq("WEBSOCKET"), eq("shelly-test"),
            eq("Switch.Set"), anyString(), any());
        verify(repository).complete(anyLong(), contains("was_on"), eq("COMPLETED"),
            isNull(), any());
        verifyNoInteractions(stateService);
    }

    @Test
    void shouldMarkTimeoutWhenShellyDoesNotRespond() {
        var transport = new FakeTransport();
        var service = service(transport, Duration.ofMillis(100));

        assertThatThrownBy(() -> service.sendSwitchSet(true))
            .isInstanceOf(RpcTimeoutException.class);

        verify(repository, timeout(1000)).complete(anyLong(), isNull(), eq("TIMEOUT"),
            contains("100 ms"), any());
        verifyNoInteractions(stateService);
    }

    @Test
    void shouldMarkSendFailureWhenWebSocketCannotSend() {
        var transport = new FakeTransport();
        var service = service(transport, Duration.ofSeconds(2));
        transport.sender = payload -> CompletableFuture.failedFuture(
            new IllegalStateException("brak połączenia"));

        assertThatThrownBy(() -> service.sendSwitchSet(true))
            .isInstanceOfSatisfying(RpcSendException.class,
                ex -> assertThat(ex.status()).isEqualTo("SEND_FAILED"));

        verify(repository).complete(anyLong(), isNull(), eq("SEND_FAILED"),
            eq("brak połączenia"), any());
        verifyNoInteractions(stateService);
    }

    @Test
    void shouldSendBootstrapStatusAfterConnection() {
        var transport = new FakeTransport();
        service(transport, Duration.ofSeconds(2));

        transport.connectedHandler.run();

        assertThat(transport.sent).hasSize(1);
        JsonNode frame = read(transport.sent.getFirst());
        assertThat(frame.get("method").asText()).isEqualTo("Switch.GetStatus");
        assertThat(frame.get("id").asLong()).isNegative();
        assertThat(frame.get("src").asText()).isEqualTo("test-src");
    }

    @Test
    void shouldRouteUnmatchedFrameToStateService() {
        var transport = new FakeTransport();
        var service = service(transport, Duration.ofSeconds(2));
        String payload = """
            {"src":"shelly-test","method":"NotifyStatus","params":{"switch:0":{"output":false}}}
            """.trim();

        transport.messageHandler.accept(payload);

        verify(stateService).acceptWebSocketMessage(payload);
        verifyNoInteractions(repository);
    }

    private ShellyWebSocketRpcService service(FakeTransport transport, Duration timeout) {
        var correlation = new RpcCorrelationService(mapper, repository,
            mock(ShellyEventPublisher.class), new RpcProperties(timeout), shelly);
        return new ShellyWebSocketRpcService(transport, correlation, stateService,
            mapper, mqtt, shelly);
    }

    private String responseFor(String requestPayload, String result) {
        try {
            JsonNode request = mapper.readTree(requestPayload);
            return "{\"id\":" + request.get("id").asLong() + ",\"result\":" + result + "}";
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private JsonNode read(String payload) {
        try {
            return mapper.readTree(payload);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static final class FakeTransport implements ShellyWebSocketTransport {
        private Consumer<String> messageHandler;
        private Runnable connectedHandler;
        private final List<String> sent = new CopyOnWriteArrayList<>();
        private Function<String, CompletableFuture<Void>> sender =
            payload -> CompletableFuture.completedFuture(null);

        @Override
        public void setMessageHandler(Consumer<String> handler) {
            this.messageHandler = handler;
        }

        @Override
        public void setConnectedHandler(Runnable handler) {
            this.connectedHandler = handler;
        }

        @Override
        public CompletableFuture<Void> send(String payload) {
            sent.add(payload);
            return sender.apply(payload);
        }

        @Override
        public ConnectionState state() {
            return new ConnectionState(true, "ws://localhost/rpc", null);
        }

        @Override
        public void close() {
        }
    }
}
