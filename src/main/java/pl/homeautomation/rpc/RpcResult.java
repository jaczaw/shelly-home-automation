package pl.homeautomation.rpc;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(name = "RpcResult", description = "Wynik synchronicznej wymiany RPC przez WebSocket")
public record RpcResult(
    @Schema(description = "Identyfikator żądania RPC", example = "1760000000000001")
    long requestId,
    @Schema(description = "Status wymiany", example = "COMPLETED",
        allowableValues = {"COMPLETED", "ERROR", "TIMEOUT", "SEND_FAILED"})
    String status,
    @Schema(description = "Surowa odpowiedź JSON urządzenia")
    String response,
    @Schema(description = "Opis błędu, jeśli wystąpił")
    String error,
    @Schema(description = "Czas zakończenia wymiany", example = "2026-12-11T10:15:30Z")
    Instant completedAt) {
}
