package pl.homeautomation.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShellyStateServiceTest {

    @Test
    void shouldExtractOutputFromStatusPayload() {
        var service = new ShellyStateService();

        service.acceptMqttMessage(
                "shelly-test/status/switch:0",
                "{\"id\":0,\"output\":true}",
                "java-home-automation/rpc"
        );

        assertThat(service.snapshot().output()).isTrue();
    }

    @Test
    void shouldTrackOnlineState() {
        var service = new ShellyStateService();

        service.acceptMqttMessage(
                "shelly-test/online",
                "true",
                "java-home-automation/rpc"
        );

        assertThat(service.snapshot().online()).isTrue();
    }
}
