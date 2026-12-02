package pl.homeautomation.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;
import pl.homeautomation.mqtt.ShellyRpcService;
import pl.homeautomation.service.ShellyStateService;
import java.nio.charset.StandardCharsets;

@Component
public class ShellyMqttMessageHandler {
    private final ShellyStateService stateService;
    private final ShellyRpcService rpcService;
    private final String responseTopic;

    public ShellyMqttMessageHandler(ShellyStateService stateService, ShellyRpcService rpcService,
                                    @Value("${automation.mqtt.client-id}") String clientId) {
        this.stateService = stateService;
        this.rpcService = rpcService;
        this.responseTopic = clientId + "/rpc";
    }

    public void handle(Message<?> message) {
        String topic = String.valueOf(message.getHeaders().get("mqtt_receivedTopic"));
        Object payload = message.getPayload();
        String body = payload instanceof byte[] bytes
            ? new String(bytes, StandardCharsets.UTF_8) : String.valueOf(payload);
        if (responseTopic.equals(topic)) rpcService.acceptResponse(body);
        else stateService.acceptMqttMessage(topic, body, responseTopic);
    }
}
