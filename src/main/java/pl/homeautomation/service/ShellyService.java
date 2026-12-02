package pl.homeautomation.service;

import org.springframework.stereotype.Service;
import pl.homeautomation.mqtt.ShellyMqttPublisher;
import pl.homeautomation.rest.ShellyRestClient;

@Service
public class ShellyService {

    private final ShellyMqttPublisher mqttPublisher;
    private final ShellyRestClient restClient;
    private final ShellyStateService stateService;

    public ShellyService(
            ShellyMqttPublisher mqttPublisher,
            ShellyRestClient restClient,
            ShellyStateService stateService) {
        this.mqttPublisher = mqttPublisher;
        this.restClient = restClient;
        this.stateService = stateService;
    }

    public CommandAccepted turnOn() {
        return new CommandAccepted("MQTT", mqttPublisher.setSwitch(true),
                "Polecenie włączenia opublikowane. Stan potwierdź przez status/zdarzenie MQTT.");
    }

    public CommandAccepted turnOff() {
        return new CommandAccepted("MQTT", mqttPublisher.setSwitch(false),
                "Polecenie wyłączenia opublikowane. Stan potwierdź przez status/zdarzenie MQTT.");
    }

    public CommandAccepted requestStatus() {
        return new CommandAccepted("MQTT", mqttPublisher.requestStatus(),
                "Żądanie Switch.GetStatus opublikowane; odpowiedź przyjdzie na temat <client-id>/rpc.");
    }

    public String turnOnViaHttp() {
        return restClient.setSwitch(true);
    }

    public String turnOffViaHttp() {
        return restClient.setSwitch(false);
    }

    public String getStatusViaHttp() {
        return restClient.getSwitchStatus();
    }

    public ShellyStateService.ShellySnapshot snapshot() {
        return stateService.snapshot();
    }

    public record CommandAccepted(String transport, long requestId, String message) {}
}
