package pl.homeautomation.mqtt;

import com.hivemq.client.mqtt.datatypes.MqttQos;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import pl.homeautomation.config.MqttProperties;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.persistence.RpcExchangeRepository;
import pl.homeautomation.rpc.RpcCommand;
import pl.homeautomation.rpc.RpcCorrelationService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class ShellyRpcService {
    private final MessageChannel outbound;
    private final RpcCorrelationService correlation;
    private final ObjectMapper mapper;
    private final String rpcTopic;
    private final String source;
    private final int switchId;

    public ShellyRpcService(MessageChannel mqttOutboundChannel, RpcCorrelationService correlation,
                            ObjectMapper mapper, MqttProperties mqtt, ShellyProperties shelly) {
        this.outbound = mqttOutboundChannel;
        this.correlation = correlation;
        this.mapper = mapper;
        this.rpcTopic = shelly.topicPrefix() + "/rpc";
        this.source = mqtt.clientId();
        this.switchId = shelly.switchId();
    }

    public RpcCommand sendSwitchSet(boolean on) {
        return send("Switch.Set", mapper.createObjectNode().put("id", switchId).put("on", on));
    }

    public RpcCommand requestStatus() {
        return send("Switch.GetStatus", mapper.createObjectNode().put("id", switchId));
    }

    private RpcCommand send(String method, JsonNode params) {
        RpcCorrelationService.PreparedRpc prepared =
            correlation.prepare("MQTT", method, params, source);

        try {
            boolean sent = outbound.send(MessageBuilder.withPayload(prepared.payload())
                .setHeader("mqtt_topic", rpcTopic)
                .setHeader("mqtt_qos", MqttQos.AT_LEAST_ONCE)
                .build());
            if (!sent) {
                throw new IllegalStateException("Kanał MQTT nie przyjął wiadomości");
            }
        } catch (RuntimeException ex) {
            correlation.fail(prepared.requestId(), "PUBLISH_FAILED", ex.getMessage());
            throw ex;
        }

        return new RpcCommand(prepared.requestId(), prepared.method(), prepared.requestedAt(),
            "Polecenie opublikowane; oczekiwanie na odpowiedź RPC.");
    }

    public void acceptResponse(String payload) {
        correlation.acceptResponse(payload);
    }

    public RpcExchangeRepository.RpcExchange find(long requestId) {
        return correlation.find(requestId);
    }
}
