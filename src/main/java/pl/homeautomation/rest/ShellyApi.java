package pl.homeautomation.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import pl.homeautomation.persistence.DeviceStateHistoryRepository.StateHistoryEntry;
import pl.homeautomation.persistence.RpcExchangeRepository.RpcExchange;
import pl.homeautomation.rpc.RpcCommand;
import pl.homeautomation.rpc.RpcResult;
import pl.homeautomation.service.ShellyStateService.ShellySnapshot;
import pl.homeautomation.service.ShellyAvailabilityService.Availability;
import pl.homeautomation.websocket.ShellyWebSocketTransport.ConnectionState;

import java.util.List;

/**
 * Kontrakt REST API sterowania Shelly.
 *
 * <p>Adnotacje OpenAPI 3 znajdują się w interfejsie, a implementacja
 * ({@link ShellyController}) pozostaje wolna od opisów dokumentacji.</p>
 */
@Tag(name = "Shelly", description = "Sterowanie przekaźnikiem Shelly Gen3 i podgląd historii")
public interface ShellyApi {

    @Operation(
        summary = "Włącz przekaźnik przez MQTT",
        description = """
            Publikuje polecenie `Switch.Set` z `on=true` na topic RPC urządzenia.
            Operacja jest asynchroniczna: odpowiedź HTTP 202 zawiera identyfikator
            żądania, którego wynik można odczytać przez `GET /api/shelly/rpc/{requestId}`.
            """)
    @ApiResponses({
        @ApiResponse(responseCode = "202", description = "Polecenie opublikowane w MQTT",
            content = @Content(schema = @Schema(implementation = RpcCommand.class))),
        @ApiResponse(responseCode = "503", description = "Nie udało się opublikować polecenia",
            content = @Content(schema = @Schema(implementation = RpcErrorResponse.class)))
    })
    @PostMapping("/on")
    ResponseEntity<RpcCommand> turnOn();

    @Operation(
        summary = "Wyłącz przekaźnik przez MQTT",
        description = """
            Publikuje polecenie `Switch.Set` z `on=false` na topic RPC urządzenia.
            Operacja jest asynchroniczna: odpowiedź HTTP 202 zawiera identyfikator
            żądania, którego wynik można odczytać przez `GET /api/shelly/rpc/{requestId}`.
            """)
    @ApiResponses({
        @ApiResponse(responseCode = "202", description = "Polecenie opublikowane w MQTT",
            content = @Content(schema = @Schema(implementation = RpcCommand.class))),
        @ApiResponse(responseCode = "503", description = "Nie udało się opublikować polecenia",
            content = @Content(schema = @Schema(implementation = RpcErrorResponse.class)))
    })
    @PostMapping("/off")
    ResponseEntity<RpcCommand> turnOff();

    @Operation(
        summary = "Zażądaj statusu przez MQTT",
        description = """
            Publikuje polecenie `Switch.GetStatus` na topic RPC urządzenia.
            Wynik jest dostępny asynchronicznie przez `GET /api/shelly/rpc/{requestId}`.
            """)
    @ApiResponses({
        @ApiResponse(responseCode = "202", description = "Żądanie statusu opublikowane w MQTT",
            content = @Content(schema = @Schema(implementation = RpcCommand.class))),
        @ApiResponse(responseCode = "503", description = "Nie udało się opublikować żądania",
            content = @Content(schema = @Schema(implementation = RpcErrorResponse.class)))
    })
    @PostMapping("/status/request")
    ResponseEntity<RpcCommand> requestStatus();

    @Operation(
        summary = "Pobierz ostatni znany stan urządzenia",
        description = """
            Zwraca stan z pamięci aplikacji, aktualizowany przez powiadomienia MQTT
            oraz WebSocket. `lastTopic` przyjmuje wartość `websocket` dla powiadomień
            odebranych kanałem WebSocket.
            """)
    @ApiResponse(responseCode = "200", description = "Ostatni znany stan urządzenia",
        content = @Content(schema = @Schema(implementation = ShellySnapshot.class)))
    @GetMapping("/status")
    ResponseEntity<ShellySnapshot> status();

    @Operation(
        summary = "Pobierz wynik wymiany RPC",
        description = """
            Zwraca zapis wymiany RPC (MQTT lub WebSocket) wraz ze statusem:
            `PENDING`, `COMPLETED`, `ERROR`, `TIMEOUT`, `PUBLISH_FAILED` lub `SEND_FAILED`.
            """)
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Znaleziona wymiana RPC",
            content = @Content(schema = @Schema(implementation = RpcExchange.class))),
        @ApiResponse(responseCode = "404", description = "Nie znaleziono wymiany o podanym identyfikatorze",
            content = @Content)
    })
    @GetMapping("/rpc/{requestId}")
    ResponseEntity<RpcExchange> rpc(
        @Parameter(description = "Identyfikator żądania RPC zwrócony przez endpoint sterujący",
            example = "1760000000000001")
        @PathVariable long requestId);

    @Operation(
        summary = "Pobierz historię stanów urządzenia",
        description = "Zwraca ostatnie wpisy historii zmian stanu przekaźnika i dostępności urządzenia.")
    @ApiResponse(responseCode = "200", description = "Lista wpisów historii, od najnowszego",
        content = @Content(array = @ArraySchema(schema = @Schema(implementation = StateHistoryEntry.class))))
    @GetMapping("/history")
    ResponseEntity<List<StateHistoryEntry>> history(
        @Parameter(description = "Maksymalna liczba wpisów (1-1000)", example = "100")
        @RequestParam(defaultValue = "100") int limit);

    @Operation(
        summary = "Pobierz dostępność urządzenia",
        description = "Oblicza procent czasu online i okresy niedostępności na podstawie historii MQTT.")
    @ApiResponse(responseCode = "200", description = "Dostępność urządzenia",
        content = @Content(schema = @Schema(implementation = Availability.class)))
    @GetMapping("/availability")
    ResponseEntity<Availability> availability(
        @Parameter(description = "Zakres analizy: 24h albo 7d", example = "24h")
        @RequestParam(defaultValue = "24h") String range);

    @Operation(
        summary = "Eksportuj historię stanów do CSV",
        description = "Zwraca ostatnie wpisy historii w formacie CSV UTF-8 z separatorem średnikowym.")
    @ApiResponse(responseCode = "200", description = "Plik CSV historii stanów",
        content = @Content(mediaType = "text/csv"))
    @GetMapping("/history/export")
    ResponseEntity<byte[]> historyExport(
        @Parameter(description = "Maksymalna liczba rekordów (1-10000)", example = "1000")
        @RequestParam(defaultValue = "1000") int limit);

    @Operation(
        summary = "Eksportuj wymiany RPC do CSV",
        description = "Zwraca ostatnie wymiany RPC w formacie CSV UTF-8 z separatorem średnikowym.")
    @ApiResponse(responseCode = "200", description = "Plik CSV wymian RPC",
        content = @Content(mediaType = "text/csv"))
    @GetMapping("/rpc/export")
    ResponseEntity<byte[]> rpcExport(
        @Parameter(description = "Maksymalna liczba rekordów (1-10000)", example = "1000")
        @RequestParam(defaultValue = "1000") int limit);

    @Operation(
        summary = "Włącz przekaźnik przez HTTP RPC",
        description = """
            Wysyła synchroniczne żądanie `Switch.Set` bezpośrednio do `SHELLY_HTTP_BASE_URL/rpc`.
            Zwraca surową odpowiedź JSON urządzenia. Endpoint nie obsługuje Digest Authentication.
            """)
    @ApiResponse(responseCode = "200", description = "Surowa odpowiedź RPC urządzenia",
        content = @Content(mediaType = "application/json", schema = @Schema(type = "string")))
    @PostMapping("/rest/on")
    ResponseEntity<String> restOn();

    @Operation(
        summary = "Wyłącz przekaźnik przez HTTP RPC",
        description = """
            Wysyła synchroniczne żądanie `Switch.Set` z `on=false` bezpośrednio do
            `SHELLY_HTTP_BASE_URL/rpc`. Zwraca surową odpowiedź JSON urządzenia.
            Endpoint nie obsługuje Digest Authentication.
            """)
    @ApiResponse(responseCode = "200", description = "Surowa odpowiedź RPC urządzenia",
        content = @Content(mediaType = "application/json", schema = @Schema(type = "string")))
    @PostMapping("/rest/off")
    ResponseEntity<String> restOff();

    @Operation(
        summary = "Pobierz status przez HTTP RPC",
        description = """
            Wysyła synchroniczne żądanie `Switch.GetStatus` bezpośrednio do
            `SHELLY_HTTP_BASE_URL/rpc`. Zwraca surową odpowiedź JSON urządzenia.
            Endpoint nie obsługuje Digest Authentication.
            """)
    @ApiResponse(responseCode = "200", description = "Surowa odpowiedź RPC urządzenia",
        content = @Content(mediaType = "application/json", schema = @Schema(type = "string")))
    @GetMapping("/rest/status")
    ResponseEntity<String> restStatus();

    @Operation(
        summary = "Pobierz informacje o urządzeniu Shelly",
        description = "Wywołuje `Shelly.GetDeviceInfo` przez HTTP RPC i zwraca surowy JSON urządzenia.")
    @ApiResponse(responseCode = "200", description = "Informacje urządzenia",
        content = @Content(mediaType = "application/json", schema = @Schema(type = "string")))
    @GetMapping("/device-info")
    ResponseEntity<String> deviceInfo();

    @Operation(
        summary = "Pobierz status systemowy Shelly",
        description = "Wywołuje `Sys.GetStatus` przez HTTP RPC i zwraca surowy JSON urządzenia.")
    @ApiResponse(responseCode = "200", description = "Status systemowy",
        content = @Content(mediaType = "application/json", schema = @Schema(type = "string")))
    @GetMapping("/sys-status")
    ResponseEntity<String> systemStatus();

    @Operation(
        summary = "Pobierz pełny status urządzenia Shelly",
        description = "Wywołuje `Shelly.GetStatus` przez HTTP RPC; odpowiedź zawiera WiFi, temperaturę i status komponentów.")
    @ApiResponse(responseCode = "200", description = "Pełny status urządzenia",
        content = @Content(mediaType = "application/json", schema = @Schema(type = "string")))
    @GetMapping("/device-status")
    ResponseEntity<String> deviceStatus();

    @Operation(
        summary = "Włącz przekaźnik przez WebSocket RPC",
        description = """
            Wysyła `Switch.Set` kanałem WebSocket i blokuje do odpowiedzi urządzenia
            lub upływu timeoutu RPC.
            """)
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Odpowiedź urządzenia (status COMPLETED)",
            content = @Content(schema = @Schema(implementation = RpcResult.class))),
        @ApiResponse(responseCode = "502", description = "Urządzenie zwróciło błąd RPC (status ERROR)",
            content = @Content(schema = @Schema(implementation = RpcResult.class))),
        @ApiResponse(responseCode = "504", description = "Brak odpowiedzi w czasie timeoutu (status TIMEOUT)",
            content = @Content(schema = @Schema(implementation = RpcErrorResponse.class))),
        @ApiResponse(responseCode = "503", description = "Nie udało się wysłać ramki (status SEND_FAILED)",
            content = @Content(schema = @Schema(implementation = RpcErrorResponse.class)))
    })
    @PostMapping("/ws/on")
    ResponseEntity<RpcResult> webSocketOn();

    @Operation(
        summary = "Wyłącz przekaźnik przez WebSocket RPC",
        description = """
            Wysyła `Switch.Set` z `on=false` kanałem WebSocket i blokuje do odpowiedzi
            urządzenia lub upływu timeoutu RPC.
            """)
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Odpowiedź urządzenia (status COMPLETED)",
            content = @Content(schema = @Schema(implementation = RpcResult.class))),
        @ApiResponse(responseCode = "502", description = "Urządzenie zwróciło błąd RPC (status ERROR)",
            content = @Content(schema = @Schema(implementation = RpcResult.class))),
        @ApiResponse(responseCode = "504", description = "Brak odpowiedzi w czasie timeoutu (status TIMEOUT)",
            content = @Content(schema = @Schema(implementation = RpcErrorResponse.class))),
        @ApiResponse(responseCode = "503", description = "Nie udało się wysłać ramki (status SEND_FAILED)",
            content = @Content(schema = @Schema(implementation = RpcErrorResponse.class)))
    })
    @PostMapping("/ws/off")
    ResponseEntity<RpcResult> webSocketOff();

    @Operation(
        summary = "Pobierz status przez WebSocket RPC",
        description = """
            Wysyła `Switch.GetStatus` kanałem WebSocket i blokuje do odpowiedzi
            urządzenia lub upływu timeoutu RPC.
            """)
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Odpowiedź urządzenia (status COMPLETED)",
            content = @Content(schema = @Schema(implementation = RpcResult.class))),
        @ApiResponse(responseCode = "502", description = "Urządzenie zwróciło błąd RPC (status ERROR)",
            content = @Content(schema = @Schema(implementation = RpcResult.class))),
        @ApiResponse(responseCode = "504", description = "Brak odpowiedzi w czasie timeoutu (status TIMEOUT)",
            content = @Content(schema = @Schema(implementation = RpcErrorResponse.class))),
        @ApiResponse(responseCode = "503", description = "Nie udało się wysłać ramki (status SEND_FAILED)",
            content = @Content(schema = @Schema(implementation = RpcErrorResponse.class)))
    })
    @PostMapping("/ws/status")
    ResponseEntity<RpcResult> webSocketStatus();

    @Operation(
        summary = "Pobierz stan połączenia WebSocket",
        description = "Zwraca informację, czy klient WebSocket jest połączony, oraz adres i ostatni błąd.")
    @ApiResponse(responseCode = "200", description = "Stan połączenia WebSocket",
        content = @Content(schema = @Schema(implementation = ConnectionState.class)))
    @GetMapping("/ws/connection")
    ResponseEntity<ConnectionState> webSocketConnection();

    @Operation(
        summary = "Strumień zdarzeń SSE",
        description = """
            Otwiera strumień Server-Sent Events. Po subskrypcji wysyłany jest aktualny
            snapshot stanu (zdarzenie `state`) i stan połączenia WebSocket (`ws`).
            Kolejne zdarzenia: `state` po każdej ramce MQTT/WebSocket, `rpc` po
            utworzeniu lub zakończeniu wymiany RPC oraz `ws` po zmianie połączenia.
            Heartbeat jest wysyłany co 15 sekund.
            """)
    @ApiResponse(responseCode = "200", description = "Strumień zdarzeń text/event-stream",
        content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE,
            schema = @Schema(type = "string")))
    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events();

    /**
     * Model błędu zwracany przez {@link RpcExceptionHandler}.
     */
    @Schema(name = "RpcErrorResponse", description = "Błąd wysyłki lub timeoutu RPC")
    record RpcErrorResponse(
        @Schema(description = "Status błędu", example = "TIMEOUT") String status,
        @Schema(description = "Opis błędu", example = "Brak odpowiedzi Shelly przez 8000 ms") String error) {
    }
}
