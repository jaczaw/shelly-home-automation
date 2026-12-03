package pl.homeautomation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties(prefix = "automation.rpc")
public record RpcProperties(@DefaultValue("8s") Duration timeout) {
}
