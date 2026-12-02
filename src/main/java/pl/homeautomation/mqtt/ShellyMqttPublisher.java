package pl.homeautomation.mqtt;

import java.util.concurrent.atomic.AtomicLong;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

@Component
public class ShellyMqttPublisher {

    private final MessageChannel outboundChannel;
    private final String rpcTopic;
    private final String source;
    private final int switchId;
    private final AtomicLong requestIds = new AtomicLong();

    public ShellyMqttPublisher(
            MessageChannel mqttOutboundChannel,
            @Value("${automation.shelly.topic-prefix}") String topicPrefix,
            @Value("${automation.mqtt.client-id}") String source,
            @Value("${automation.shelly.switch-id}") int switchId) {
        this.outboundChannel = mqttOutboundChannel;
        this.rpcTopic = topicPrefix + "/rpc";
        this.source = source;
        this.switchId = switchId;
    }

    public long setSwitch(boolean on) {
        long id = requestIds.incrementAndGet();
        String payload = """
                {
                  "id": %d,
                  "src": "%s",
                  "method": "Switch.Set",
                  "params": {
                    "id": %d,
                    "on": %s
                  }
                }
                """.formatted(id, escapeJson(source), switchId, on);

        outboundChannel.send(MessageBuilder.withPayload(payload)
                .setHeader("mqtt_topic", rpcTopic)
                .setHeader("mqtt_qos",
                        com.hivemq.client.mqtt.datatypes.MqttQos.AT_LEAST_ONCE)
                .build());

        return id;
    }

    public long requestStatus() {
        long id = requestIds.incrementAndGet();
        String payload = """
                {
                  "id": %d,
                  "src": "%s",
                  "method": "Switch.GetStatus",
                  "params": {"id": %d}
                }
                """.formatted(id, escapeJson(source), switchId);

        outboundChannel.send(MessageBuilder.withPayload(payload)
                .setHeader("mqtt_topic", rpcTopic)
                .setHeader("mqtt_qos",
                        com.hivemq.client.mqtt.datatypes.MqttQos.AT_LEAST_ONCE)
                .build());

        return id;
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
