package pl.homeautomation.service;

import org.junit.jupiter.api.Test;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.persistence.DeviceStateHistoryRepository;
import pl.homeautomation.persistence.DeviceStateHistoryRepository.AvailabilityEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ShellyAvailabilityServiceTest {
    private final ShellyProperties properties = new ShellyProperties(
        "shelly-test", "shelly-test", 0, "http://localhost", "ws://localhost/rpc");

    @Test
    void shouldRejectUnsupportedRange() {
        var repository = mock(DeviceStateHistoryRepository.class);
        var service = new ShellyAvailabilityService(repository, properties);

        assertThat(org.assertj.core.api.Assertions.catchThrowable(
            () -> service.availability("2h")))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldCalculateAvailabilityFromOnlineEvents() {
        var repository = mock(DeviceStateHistoryRepository.class);
        var now = Instant.now();
        when(repository.findAvailabilityEvents(eq("shelly-test"), any(), any()))
            .thenReturn(List.of(
                new AvailabilityEvent(now.minus(Duration.ofHours(24)), false),
                new AvailabilityEvent(now.minus(Duration.ofHours(12)), true)
            ));

        var result = new ShellyAvailabilityService(repository, properties).availability("24h");

        assertThat(result.onlinePercentage()).isBetween(49.9, 50.1);
        assertThat(result.currentOnline()).isTrue();
        assertThat(result.outages()).hasSize(1);
        assertThat(result.outages().getFirst().durationSeconds()).isBetween(43199L, 43201L);
    }
}
