package pl.homeautomation.service;

import org.junit.jupiter.api.Test;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.events.ShellyEventPublisher;
import pl.homeautomation.persistence.DeviceStateHistoryRepository;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ShellyStateServiceTest {
    private final ShellyProperties properties = new ShellyProperties(
        "shelly-test", "shelly-test", 0, "http://localhost", "ws://localhost/rpc");

    @Test
    void shouldExtractOutputAndPersistHistory() {
        var repository = mock(DeviceStateHistoryRepository.class);
        var service = new ShellyStateService(repository, mock(ShellyEventPublisher.class),
            new ObjectMapper(), properties);
        service.acceptMqttMessage("shelly-test/status/switch:0",
            "{\"id\":0,\"output\":true}");
        assertThat(service.snapshot().output()).isTrue();
        verify(repository).append(eq("shelly-test"), eq("switch:0"), eq(true), isNull(),
            eq("shelly-test/status/switch:0"), eq("{\"id\":0,\"output\":true}"), any());
    }

    @Test
    void shouldPersistOnlineState() {
        var repository = mock(DeviceStateHistoryRepository.class);
        var service = new ShellyStateService(repository, mock(ShellyEventPublisher.class),
            new ObjectMapper(), properties);
        service.acceptMqttMessage("shelly-test/online", "true");
        assertThat(service.snapshot().online()).isTrue();
        verify(repository).append(eq("shelly-test"), eq("device"), isNull(), eq(true),
            eq("shelly-test/online"), eq("true"), any());
    }

    @Test
    void shouldExtractOutputFromWebSocketNotification() {
        var repository = mock(DeviceStateHistoryRepository.class);
        var service = new ShellyStateService(repository, mock(ShellyEventPublisher.class),
            new ObjectMapper(), properties);
        String payload = """
            {"src":"shelly-test","method":"NotifyStatus","params":{"switch:0":{"id":0,"output":true}}}
            """.trim();

        service.acceptWebSocketMessage(payload);

        assertThat(service.snapshot().output()).isTrue();
        assertThat(service.snapshot().lastTopic()).isEqualTo("websocket");
        verify(repository).append(eq("shelly-test"), eq("switch"), eq(true), isNull(),
            eq("websocket"), eq(payload), any());
    }
}
