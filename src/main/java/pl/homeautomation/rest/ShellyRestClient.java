package pl.homeautomation.rest;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import pl.homeautomation.config.ShellyProperties;

@Component
public class ShellyRestClient {

    private final RestClient restClient;
    private final int switchId;

    public ShellyRestClient(RestClient.Builder builder, ShellyProperties shelly) {
        this.restClient = builder.baseUrl(shelly.httpBaseUrl()).build();
        this.switchId = shelly.switchId();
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
