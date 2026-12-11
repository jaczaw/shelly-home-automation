package pl.homeautomation.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import pl.homeautomation.events.ShellyEventPublisher;
import pl.homeautomation.persistence.DeviceStateHistoryRepository.StateHistoryEntry;
import pl.homeautomation.persistence.RpcExchangeRepository.RpcExchange;
import pl.homeautomation.rpc.RpcCommand;
import pl.homeautomation.rpc.RpcResult;
import pl.homeautomation.service.ShellyService;
import pl.homeautomation.service.ShellyStateService.ShellySnapshot;
import pl.homeautomation.service.ShellyAvailabilityService.Availability;
import pl.homeautomation.websocket.ShellyWebSocketTransport.ConnectionState;

import java.util.List;

@RestController
@RequestMapping("/api/shelly")
public class ShellyController implements ShellyApi {
    private final ShellyService service;
    private final ShellyEventPublisher events;

    public ShellyController(ShellyService service, ShellyEventPublisher events) {
        this.service = service;
        this.events = events;
    }

    @Override
    public ResponseEntity<RpcCommand> turnOn() { return ResponseEntity.accepted().body(service.turnOn()); }

    @Override
    public ResponseEntity<RpcCommand> turnOff() { return ResponseEntity.accepted().body(service.turnOff()); }

    @Override
    public ResponseEntity<RpcCommand> requestStatus() {
        return ResponseEntity.accepted().body(service.requestStatus());
    }

    @Override
    public ResponseEntity<ShellySnapshot> status() { return ResponseEntity.ok(service.snapshot()); }

    @Override
    public ResponseEntity<RpcExchange> rpc(long requestId) {
        RpcExchange result = service.rpcExchange(requestId);
        return result == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(result);
    }

    @Override
    public ResponseEntity<List<StateHistoryEntry>> history(int limit) {
        return ResponseEntity.ok(service.history(limit));
    }

    @Override
    public ResponseEntity<Availability> availability(String range) {
        return ResponseEntity.ok(service.availability(range));
    }

    @Override
    public ResponseEntity<byte[]> historyExport(int limit) {
        return csvResponse("shelly-history.csv", service.historyCsv(limit));
    }

    @Override
    public ResponseEntity<byte[]> rpcExport(int limit) {
        return csvResponse("shelly-rpc-exchanges.csv", service.rpcCsv(limit));
    }

    @Override
    public ResponseEntity<String> restOn() { return ResponseEntity.ok(service.turnOnViaHttp()); }

    @Override
    public ResponseEntity<String> restOff() { return ResponseEntity.ok(service.turnOffViaHttp()); }

    @Override
    public ResponseEntity<String> restStatus() { return ResponseEntity.ok(service.getStatusViaHttp()); }

    @Override
    public ResponseEntity<String> deviceInfo() {
        return ResponseEntity.ok(service.getDeviceInfoViaHttp());
    }

    @Override
    public ResponseEntity<String> systemStatus() {
        return ResponseEntity.ok(service.getSystemStatusViaHttp());
    }

    @Override
    public ResponseEntity<String> deviceStatus() {
        return ResponseEntity.ok(service.getDeviceStatusViaHttp());
    }

    @Override
    public ResponseEntity<RpcResult> webSocketOn() {
        return webSocketResponse(service.turnOnViaWebSocket());
    }

    @Override
    public ResponseEntity<RpcResult> webSocketOff() {
        return webSocketResponse(service.turnOffViaWebSocket());
    }

    @Override
    public ResponseEntity<RpcResult> webSocketStatus() {
        return webSocketResponse(service.getStatusViaWebSocket());
    }

    @Override
    public ResponseEntity<ConnectionState> webSocketConnection() {
        return ResponseEntity.ok(service.webSocketState());
    }

    @Override
    public SseEmitter events() {
        return events.subscribe(service.snapshot(), service.webSocketState());
    }

    private ResponseEntity<RpcResult> webSocketResponse(RpcResult result) {
        if ("ERROR".equals(result.status())) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(result);
        }
        return ResponseEntity.ok(result);
    }

    private ResponseEntity<byte[]> csvResponse(String filename, byte[] content) {
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("text/csv"))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
            .body(content);
    }
}
