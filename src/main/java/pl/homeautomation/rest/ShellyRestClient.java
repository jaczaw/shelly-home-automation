package pl.homeautomation.rest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ShellyRestClient {

    private final RestClient restClient;
    private final int switchId;

    public ShellyRestClient(
            RestClient.Builder builder,
            @Value("${automation.shelly.http-base-url}") String baseUrl,
            @Value("${automation.shelly.switch-id}") int switchId) {

        this.restClient = builder.baseUrl(baseUrl).build();
        this.switchId = switchId;
    }

    public String setSwitch(boolean on) {
        String body = """
                {
                  "id": 1,
                  "method": "Switch.Set",
                  "params": {"id": %d, "on": %s}
                }
                """.formatted(switchId, on);

        return restClient.post()
                .uri("/rpc")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
    }

    public String getSwitchStatus() {
        String body = """
                {
                  "id": 2,
                  "method": "Switch.GetStatus",
                  "params": {"id": %d}
                }
                """.formatted(switchId);

        return restClient.post()
                .uri("/rpc")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
    }
}
