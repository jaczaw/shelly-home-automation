package pl.homeautomation.rest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pl.homeautomation.service.ShellyService;

@RestController
@RequestMapping("/api/shelly")
public class ShellyController {
    private final ShellyService service;
    public ShellyController(ShellyService service) { this.service = service; }

    @PostMapping("/on")
    public ResponseEntity<?> turnOn() { return ResponseEntity.accepted().body(service.turnOn()); }

    @PostMapping("/off")
    public ResponseEntity<?> turnOff() { return ResponseEntity.accepted().body(service.turnOff()); }

    @PostMapping("/status/request")
    public ResponseEntity<?> requestStatus() {
        return ResponseEntity.accepted().body(service.requestStatus());
    }

    @GetMapping("/status")
    public ResponseEntity<?> status() { return ResponseEntity.ok(service.snapshot()); }

    @GetMapping("/rpc/{requestId}")
    public ResponseEntity<?> rpc(@PathVariable long requestId) {
        Object result = service.rpcExchange(requestId);
        return result == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(result);
    }

    @GetMapping("/history")
    public ResponseEntity<?> history(@RequestParam(defaultValue = "100") int limit) {
        return ResponseEntity.ok(service.history(limit));
    }

    @PostMapping("/rest/on")
    public ResponseEntity<String> restOn() { return ResponseEntity.ok(service.turnOnViaHttp()); }

    @PostMapping("/rest/off")
    public ResponseEntity<String> restOff() { return ResponseEntity.ok(service.turnOffViaHttp()); }

    @GetMapping("/rest/status")
    public ResponseEntity<String> restStatus() { return ResponseEntity.ok(service.getStatusViaHttp()); }
}
