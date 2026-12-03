package pl.homeautomation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "automation.shelly")
public record ShellyProperties(
        String deviceId,
        String topicPrefix,
        int switchId,
        String httpBaseUrl) {
}
