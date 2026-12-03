package pl.homeautomation.service;

import org.junit.jupiter.api.Test;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.persistence.DeviceStateHistoryRepository;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ShellyStateServiceTest {
    @Test
    void shouldExtractOutputAndPersistHistory() {
        var repository = mock(DeviceStateHistoryRepository.class);
        var service = new ShellyStateService(repository, new ObjectMapper(),
            new ShellyProperties("shelly-test", "shelly-test", 0, "http://localhost"));
        service.acceptMqttMessage("shelly-test/status/switch:0",
            "{\"id\":0,\"output\":true}", "java-home-automation/rpc");
        assertThat(service.snapshot().output()).isTrue();
        verify(repository).append(eq("shelly-test"), eq("switch:0"), eq(true), isNull(),
            eq("shelly-test/status/switch:0"), eq("{\"id\":0,\"output\":true}"), any());
    }

    @Test
    void shouldPersistOnlineState() {
        var repository = mock(DeviceStateHistoryRepository.class);
        var service = new ShellyStateService(repository, new ObjectMapper(),
            new ShellyProperties("shelly-test", "shelly-test", 0, "http://localhost"));
        service.acceptMqttMessage("shelly-test/online", "true", "java-home-automation/rpc");
        assertThat(service.snapshot().online()).isTrue();
        verify(repository).append(eq("shelly-test"), eq("device"), isNull(), eq(true),
            eq("shelly-test/online"), eq("true"), any());
    }
}
