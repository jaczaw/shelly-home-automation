package pl.homeautomation.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;
import pl.homeautomation.service.ShellyStateService;

@Component
public class ShellyMqttMessageHandler {

    private final ShellyStateService stateService;
    private final String responseTopic;

    public ShellyMqttMessageHandler(
            ShellyStateService stateService,
            @Value("${automation.mqtt.client-id}") String clientId) {
        this.stateService = stateService;
        this.responseTopic = clientId + "/rpc";
    }

    public void handle(Message<?> message) {
        String topic = String.valueOf(
                message.getHeaders().get("mqtt_receivedTopic"));
        Object payload = message.getPayload();
        String body = payload instanceof byte[] bytes
                ? new String(bytes, java.nio.charset.StandardCharsets.UTF_8)
                : String.valueOf(payload);

        stateService.acceptMqttMessage(topic, body, responseTopic);
    }
}
