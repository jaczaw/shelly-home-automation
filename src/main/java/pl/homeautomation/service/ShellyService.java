package pl.homeautomation.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pl.homeautomation.mqtt.ShellyMqttPublisher;
import pl.homeautomation.mqtt.ShellyRpcService;
import pl.homeautomation.persistence.DeviceStateHistoryRepository;
import pl.homeautomation.rest.ShellyRestClient;
import java.util.List;

@Service
public class ShellyService {
    private final ShellyMqttPublisher mqttPublisher;
    private final ShellyRpcService rpcService;
    private final ShellyRestClient restClient;
    private final ShellyStateService stateService;
    private final DeviceStateHistoryRepository history;
    private final String deviceId;

    public ShellyService(ShellyMqttPublisher mqttPublisher, ShellyRpcService rpcService,
                         ShellyRestClient restClient, ShellyStateService stateService,
                         DeviceStateHistoryRepository history,
                         @Value("${automation.shelly.device-id}") String deviceId) {
        this.mqttPublisher = mqttPublisher;
        this.rpcService = rpcService;
        this.restClient = restClient;
        this.stateService = stateService;
        this.history = history;
        this.deviceId = deviceId;
    }

    public ShellyRpcService.RpcCommand turnOn() { return mqttPublisher.setSwitch(true); }
    public ShellyRpcService.RpcCommand turnOff() { return mqttPublisher.setSwitch(false); }
    public ShellyRpcService.RpcCommand requestStatus() { return mqttPublisher.requestStatus(); }
    public Object rpcExchange(long requestId) { return rpcService.find(requestId); }
    public List<DeviceStateHistoryRepository.StateHistoryEntry> history(int limit) {
        return history.findRecent(deviceId, limit);
    }
    public ShellyStateService.ShellySnapshot snapshot() { return stateService.snapshot(); }
    public String turnOnViaHttp() { return restClient.setSwitch(true); }
    public String turnOffViaHttp() { return restClient.setSwitch(false); }
    public String getStatusViaHttp() { return restClient.getSwitchStatus(); }
}
