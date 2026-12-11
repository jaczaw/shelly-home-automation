package pl.homeautomation.rpc;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(name = "RpcCommand", description = "Polecenie RPC opublikowane w MQTT")
public record RpcCommand(
    @Schema(description = "Identyfikator żądania RPC", example = "1760000000000001")
    long requestId,
    @Schema(description = "Metoda RPC", example = "Switch.Set")
    String method,
    @Schema(description = "Czas publikacji polecenia", example = "2026-12-11T10:15:30Z")
    Instant requestedAt,
    @Schema(description = "Opublikowany payload JSON")
    String message) {
}
