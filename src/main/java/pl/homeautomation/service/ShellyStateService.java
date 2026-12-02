package pl.homeautomation.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pl.homeautomation.persistence.DeviceStateHistoryRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class ShellyStateService {
    private final DeviceStateHistoryRepository history;
    private final ObjectMapper mapper;
    private final String deviceId;
    private final AtomicReference<Boolean> output = new AtomicReference<>();
    private final AtomicReference<Boolean> online = new AtomicReference<>();
    private final AtomicReference<String> lastMessage = new AtomicReference<>();
    private final AtomicReference<String> lastTopic = new AtomicReference<>();
    private final AtomicReference<Instant> lastUpdate = new AtomicReference<>();

    public ShellyStateService(DeviceStateHistoryRepository history, ObjectMapper mapper,
                              @Value("${automation.shelly.device-id}") String deviceId) {
        this.history = history;
        this.mapper = mapper;
        this.deviceId = deviceId;
    }

    public void acceptMqttMessage(String topic, String payload, String rpcResponseTopic) {
        Instant now = Instant.now();
        lastMessage.set(payload);
        lastTopic.set(topic);
        lastUpdate.set(now);

        if (topic.endsWith("/online")) {
            Boolean value = Boolean.parseBoolean(payload.trim());
            online.set(value);
            history.append(deviceId, "device", output.get(), value, topic, payload, now);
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
    }

    public ShellySnapshot snapshot() {
        return new ShellySnapshot(output.get(), online.get(), lastTopic.get(),
                                  lastMessage.get(), lastUpdate.get());
    }

    public record ShellySnapshot(Boolean output, Boolean online, String lastTopic,
                                 String lastMessage, Instant lastUpdate) {}
}
