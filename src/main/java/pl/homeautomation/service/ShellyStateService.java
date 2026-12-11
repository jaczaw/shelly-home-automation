package pl.homeautomation.service;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.stereotype.Service;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.events.ShellyEventPublisher;
import pl.homeautomation.persistence.DeviceStateHistoryRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class ShellyStateService {
    private final DeviceStateHistoryRepository history;
    private final ShellyEventPublisher events;
    private final ObjectMapper mapper;
    private final String deviceId;
    private final AtomicReference<Boolean> output = new AtomicReference<>();
    private final AtomicReference<Boolean> online = new AtomicReference<>();
    private final AtomicReference<String> lastMessage = new AtomicReference<>();
    private final AtomicReference<String> lastTopic = new AtomicReference<>();
    private final AtomicReference<Instant> lastUpdate = new AtomicReference<>();

    public ShellyStateService(DeviceStateHistoryRepository history, ShellyEventPublisher events,
                              ObjectMapper mapper, ShellyProperties shelly) {
        this.history = history;
        this.events = events;
        this.mapper = mapper;
        this.deviceId = shelly.deviceId();
    }

    public void acceptMqttMessage(String topic, String payload) {
        acceptMessage(topic, payload);
    }

    public void acceptWebSocketMessage(String payload) {
        acceptMessage("websocket", payload);
    }

    private void acceptMessage(String topic, String payload) {
        Instant now = Instant.now();
        lastMessage.set(payload);
        lastTopic.set(topic);
        lastUpdate.set(now);

        if (topic.endsWith("/online")) {
            Boolean value = Boolean.parseBoolean(payload.trim());
            online.set(value);
            history.append(deviceId, "device", output.get(), value, topic, payload, now);
            events.publishSnapshot(snapshot());
            return;
        }

        try {
            JsonNode root = mapper.readTree(payload);
            JsonNode outputNode = root.findValue("output");
            if (outputNode != null && outputNode.isBoolean()) {
                Boolean value = outputNode.booleanValue();
                output.set(value);
                String component = topic.contains("switch:")
                    ? topic.substring(topic.lastIndexOf('/') + 1) : "switch";
                history.append(deviceId, component, value, online.get(), topic, payload, now);
            }
        } catch (Exception _) {
            // Invalid/non-JSON payloads are not interpreted as device state.
        }
        events.publishSnapshot(snapshot());
    }

    public ShellySnapshot snapshot() {
        return new ShellySnapshot(output.get(), online.get(), lastTopic.get(),
                                  lastMessage.get(), lastUpdate.get());
    }

    @Schema(name = "ShellySnapshot", description = "Ostatni znany stan urządzenia z pamięci aplikacji")
    public record ShellySnapshot(
        @Schema(description = "Stan wyjścia przekaźnika, jeśli znany") Boolean output,
        @Schema(description = "Dostępność urządzenia w MQTT, jeśli znana") Boolean online,
        @Schema(description = "Topic ostatniej wiadomości lub `websocket`") String lastTopic,
        @Schema(description = "Payload ostatniej wiadomości") String lastMessage,
        @Schema(description = "Czas ostatniej aktualizacji", example = "2026-12-11T10:15:30Z")
        Instant lastUpdate) {}
}
