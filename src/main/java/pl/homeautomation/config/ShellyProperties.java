package pl.homeautomation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "automation.shelly")
public record ShellyProperties(
        String deviceId,
        String topicPrefix,
        int switchId,
        String httpBaseUrl,
        @DefaultValue("") String websocketUrl) {
}
