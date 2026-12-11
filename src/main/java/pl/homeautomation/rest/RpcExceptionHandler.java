package pl.homeautomation.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import pl.homeautomation.rpc.RpcSendException;
import pl.homeautomation.rpc.RpcTimeoutException;

import java.util.Map;

@RestControllerAdvice
public class RpcExceptionHandler {

    @ExceptionHandler(RpcTimeoutException.class)
    public ResponseEntity<Map<String, String>> handleTimeout(RpcTimeoutException ex) {
        return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
            .body(Map.of("status", "TIMEOUT", "error", message(ex)));
    }

    @ExceptionHandler(RpcSendException.class)
    public ResponseEntity<Map<String, String>> handleSendFailure(RpcSendException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of("status", ex.status(), "error", message(ex)));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest()
            .body(Map.of("status", "BAD_REQUEST", "error", message(ex)));
    }

    private static String message(RuntimeException ex) {
        return ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
    }
}
