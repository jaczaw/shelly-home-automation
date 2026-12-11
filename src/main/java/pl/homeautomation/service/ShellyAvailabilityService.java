package pl.homeautomation.service;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.stereotype.Service;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.persistence.DeviceStateHistoryRepository;
import pl.homeautomation.persistence.DeviceStateHistoryRepository.AvailabilityEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class ShellyAvailabilityService {
    private final DeviceStateHistoryRepository history;
    private final String deviceId;

    public ShellyAvailabilityService(DeviceStateHistoryRepository history, ShellyProperties shelly) {
        this.history = history;
        this.deviceId = shelly.deviceId();
    }

    public Availability availability(String range) {
        Duration duration = parseRange(range);
        Instant to = Instant.now();
        Instant from = to.minus(duration);
        List<AvailabilityEvent> events = history.findAvailabilityEvents(deviceId, from, to);

        Boolean current = events.isEmpty() ? null : events.getFirst().online();
        Instant cursor = from;
        long onlineSeconds = 0;
        List<Outage> outages = new ArrayList<>();

        for (AvailabilityEvent event : events) {
            Instant eventAt = event.observedAt().isBefore(from) ? from : event.observedAt();
            if (current != null && eventAt.isAfter(cursor)) {
                long seconds = Duration.between(cursor, eventAt).toSeconds();
                if (current) {
                    onlineSeconds += seconds;
                } else {
                    outages.add(new Outage(cursor, eventAt, seconds));
                }
            }
            cursor = eventAt;
            current = event.online();
        }

        if (current != null && to.isAfter(cursor)) {
            long seconds = Duration.between(cursor, to).toSeconds();
            if (current) {
                onlineSeconds += seconds;
            } else {
                outages.add(new Outage(cursor, to, seconds));
            }
        }

        long totalSeconds = duration.toSeconds();
        double percentage = current == null && events.isEmpty()
            ? 0.0
            : onlineSeconds * 100.0 / totalSeconds;
        return new Availability(range, from, to, percentage, current, outages);
    }

    private Duration parseRange(String range) {
        return switch (range == null ? "24h" : range.trim().toLowerCase()) {
            case "24h" -> Duration.ofHours(24);
            case "7d" -> Duration.ofDays(7);
            default -> throw new IllegalArgumentException(
                "Nieobsługiwany zakres. Użyj `24h` albo `7d`.");
        };
    }

    @Schema(name = "ShellyAvailability", description = "Dostępność Shelly w wybranym okresie")
    public record Availability(
        @Schema(description = "Wybrany zakres", example = "24h") String range,
        @Schema(description = "Początek okresu") Instant from,
        @Schema(description = "Koniec okresu") Instant to,
        @Schema(description = "Procent czasu online", example = "99.85") double onlinePercentage,
        @Schema(description = "Ostatni znany stan online") Boolean currentOnline,
        @Schema(description = "Okresy niedostępności") List<Outage> outages) {}

    @Schema(name = "ShellyOutage", description = "Okres niedostępności Shelly")
    public record Outage(
        @Schema(description = "Początek niedostępności") Instant from,
        @Schema(description = "Koniec niedostępności") Instant to,
        @Schema(description = "Czas niedostępności w sekundach") long durationSeconds) {}
}
