package pl.homeautomation.config;

import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt3.Mqtt3Client;
import com.hivemq.client.mqtt.mqtt3.message.connect.Mqtt3Connect;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.integration.channel.DirectChannel;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.mqtt.client.core.Mqtt3ClientManager;
import org.springframework.integration.mqtt.client.inbound.Mqtt3MessageDrivenChannelAdapter;
import org.springframework.integration.mqtt.client.outbound.Mqtt3MessageHandler;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHandler;

import java.nio.charset.StandardCharsets;

@Configuration
public class MqttConfiguration {

    @Bean
    Mqtt3ClientManager mqtt3ClientManager(
            @Value("${automation.mqtt.host}") String host,
            @Value("${automation.mqtt.port}") int port,
            @Value("${automation.mqtt.client-id}") String clientId,
            @Value("${automation.mqtt.username:}") String username,
            @Value("${automation.mqtt.password:}") String password) {

        var clientConfig = Mqtt3Client.builder()
                .identifier(clientId)
                .serverHost(host)
                .serverPort(port)
                .automaticReconnectWithDefaultConfig()
                .build()
                .getConfig();

        var manager = new Mqtt3ClientManager(clientConfig);
        var connectBuilder = Mqtt3Connect.builder()
                .cleanSession(true)
                .keepAlive(60);

        if (!username.isBlank()) {
            connectBuilder.simpleAuth()
                    .username(username)
                    .password(password.getBytes(StandardCharsets.UTF_8))
                    .applySimpleAuth();
        }

        manager.setMqttConnect(connectBuilder.build());
        return manager;
    }

    @Bean
    MessageChannel mqttOutboundChannel() {
        return new DirectChannel();
    }

    @Bean
    @ServiceActivator(inputChannel = "mqttOutboundChannel")
    MessageHandler mqttOutboundHandler(Mqtt3ClientManager manager) {
        var handler = new Mqtt3MessageHandler(manager);
        handler.setDefaultQos(MqttQos.AT_LEAST_ONCE);
        return handler;
    }

    @Bean
    IntegrationFlow mqttInboundFlow(
            Mqtt3ClientManager manager,
            ShellyMqttMessageHandler messageHandler,
            @Value("${automation.shelly.topic-prefix}") String topicPrefix,
            @Value("${automation.mqtt.client-id}") String clientId,
            @Value("${automation.shelly.switch-id}") int switchId) {

        // Shelly Gen2/Gen3:
        // - odpowiedzi RPC: <src>/rpc
        // - powiadomienia: <topic-prefix>/events/rpc
        // - LWT/online: <topic-prefix>/online
        // - pełny status (jeśli status_ntf jest włączone):
        //   <topic-prefix>/status/switch:<id>
        var adapter = new Mqtt3MessageDrivenChannelAdapter(
                manager,
                clientId + "/rpc",
                topicPrefix + "/events/rpc",
                topicPrefix + "/online",
                topicPrefix + "/status/switch:" + switchId
        );
        adapter.setQos(MqttQos.AT_LEAST_ONCE);
        adapter.setPayloadType(String.class);

        return IntegrationFlow.from(adapter)
                .handle(messageHandler, "handle")
                .get();
    }
}
