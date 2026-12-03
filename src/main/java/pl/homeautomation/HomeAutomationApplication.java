package pl.homeautomation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.integration.config.EnableIntegration;

@SpringBootApplication
@EnableIntegration
@ConfigurationPropertiesScan
public class HomeAutomationApplication {

    public static void main(String[] args) {
        SpringApplication.run(HomeAutomationApplication.class, args);
    }
}
