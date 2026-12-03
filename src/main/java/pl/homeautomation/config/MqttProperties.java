package pl.homeautomation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "automation.mqtt")
public record MqttProperties(
        String host,
        int port,
        String clientId,
        String username,
        String password,
        @DefaultValue("1") int qos) {
}
