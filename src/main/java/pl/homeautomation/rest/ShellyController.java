package pl.homeautomation.rest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.homeautomation.service.ShellyService;
import pl.homeautomation.service.ShellyStateService;

@RestController
@RequestMapping("/api/shelly")
public class ShellyController {

    private final ShellyService shellyService;

    public ShellyController(ShellyService shellyService) {
        this.shellyService = shellyService;
    }

    @PostMapping("/on")
    public ResponseEntity<ShellyService.CommandAccepted> turnOn() {
        return ResponseEntity.accepted().body(shellyService.turnOn());
    }

    @PostMapping("/off")
    public ResponseEntity<ShellyService.CommandAccepted>turnOff() {
        return ResponseEntity.accepted().body(shellyService.turnOff());
    }

    @PostMapping("/status/request")
    public ResponseEntity<ShellyService.CommandAccepted> requestStatus() {
        return ResponseEntity.accepted().body(shellyService.requestStatus());
    }

    @GetMapping("/status")
    public ResponseEntity<ShellyStateService.ShellySnapshot> mqttSnapshot() {
        return ResponseEntity.ok(shellyService.snapshot());
    }

    @PostMapping("/rest/on")
    public ResponseEntity<String> turnOnViaRest() {
        return ResponseEntity.ok(shellyService.turnOnViaHttp());
    }

    @PostMapping("/rest/off")
    public ResponseEntity<String> turnOffViaRest() {
        return ResponseEntity.ok(shellyService.turnOffViaHttp());
    }

    @GetMapping("/rest/status")
    public ResponseEntity<String> statusViaRest() {
        return ResponseEntity.ok(shellyService.getStatusViaHttp());
    }
}
