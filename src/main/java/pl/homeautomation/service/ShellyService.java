package pl.homeautomation.service;

import org.springframework.stereotype.Service;
import pl.homeautomation.config.ShellyProperties;
import pl.homeautomation.mqtt.ShellyMqttPublisher;
import pl.homeautomation.persistence.DeviceStateHistoryRepository;
import pl.homeautomation.persistence.RpcExchangeRepository.RpcExchange;
import pl.homeautomation.rest.ShellyRestClient;
import pl.homeautomation.rpc.RpcCommand;
import pl.homeautomation.rpc.RpcCorrelationService;
import pl.homeautomation.rpc.RpcResult;
import pl.homeautomation.websocket.ShellyWebSocketRpcService;
import pl.homeautomation.websocket.ShellyWebSocketTransport;
import java.util.List;

@Service
public class ShellyService {
    private final ShellyMqttPublisher mqttPublisher;
    private final RpcCorrelationService rpcCorrelation;
    private final ShellyWebSocketRpcService webSocketRpcService;
    private final ShellyRestClient restClient;
    private final ShellyStateService stateService;
    private final DeviceStateHistoryRepository history;
    private final ShellyAvailabilityService availabilityService;
    private final CsvExportService csvExport;
    private final String deviceId;

    public ShellyService(ShellyMqttPublisher mqttPublisher,
                         RpcCorrelationService rpcCorrelation,
                         ShellyWebSocketRpcService webSocketRpcService,
                         ShellyRestClient restClient, ShellyStateService stateService,
                         DeviceStateHistoryRepository history,
                         ShellyAvailabilityService availabilityService,
                         CsvExportService csvExport,
                         ShellyProperties shelly) {
        this.mqttPublisher = mqttPublisher;
        this.rpcCorrelation = rpcCorrelation;
        this.webSocketRpcService = webSocketRpcService;
        this.restClient = restClient;
        this.stateService = stateService;
        this.history = history;
        this.availabilityService = availabilityService;
        this.csvExport = csvExport;
        this.deviceId = shelly.deviceId();
    }

    public RpcCommand turnOn() { return mqttPublisher.setSwitch(true); }
    public RpcCommand turnOff() { return mqttPublisher.setSwitch(false); }
    public RpcCommand requestStatus() { return mqttPublisher.requestStatus(); }
    public RpcExchange rpcExchange(long requestId) { return rpcCorrelation.find(requestId); }
    public List<DeviceStateHistoryRepository.StateHistoryEntry> history(int limit) {
        return history.findRecent(deviceId, limit);
    }
    public ShellyAvailabilityService.Availability availability(String range) {
        return availabilityService.availability(range);
    }
    public byte[] historyCsv(int limit) {
        return csvExport.historyCsv(history.findRecentForExport(deviceId, limit));
    }
    public byte[] rpcCsv(int limit) {
        return csvExport.rpcCsv(rpcCorrelation.findRecentForExport(limit));
    }
    public ShellyStateService.ShellySnapshot snapshot() { return stateService.snapshot(); }
    public String turnOnViaHttp() { return restClient.setSwitch(true); }
    public String turnOffViaHttp() { return restClient.setSwitch(false); }
    public String getStatusViaHttp() { return restClient.getSwitchStatus(); }
    public String getDeviceInfoViaHttp() { return restClient.getDeviceInfo(); }
    public String getSystemStatusViaHttp() { return restClient.getSystemStatus(); }
    public String getDeviceStatusViaHttp() { return restClient.getDeviceStatus(); }

    public RpcResult turnOnViaWebSocket() { return webSocketRpcService.sendSwitchSet(true); }
    public RpcResult turnOffViaWebSocket() { return webSocketRpcService.sendSwitchSet(false); }
    public RpcResult getStatusViaWebSocket() { return webSocketRpcService.requestStatus(); }
    public ShellyWebSocketTransport.ConnectionState webSocketState() {
        return webSocketRpcService.connectionState();
    }
}
