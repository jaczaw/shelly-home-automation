package pl.homeautomation.service;

import org.springframework.stereotype.Service;
import pl.homeautomation.persistence.DeviceStateHistoryRepository.StateHistoryEntry;
import pl.homeautomation.persistence.RpcExchangeRepository.RpcExchange;
import de.siegmar.fastcsv.writer.CsvWriter;
import de.siegmar.fastcsv.writer.LineDelimiter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@Service
public class CsvExportService {

    public byte[] historyCsv(List<StateHistoryEntry> entries) {
        ByteArrayOutputStream output = output();
        CsvWriter writer = writer(output);
        writer.writeRecord("id", "device_id", "component", "output", "online",
            "topic", "payload", "observed_at");
        for (StateHistoryEntry entry : entries) {
            writer.writeRecord(values(entry.id(), entry.deviceId(), entry.component(), entry.output(),
                entry.online(), entry.topic(), entry.payload(), entry.observedAt()));
        }
        return close(writer, output);
    }

    public byte[] rpcCsv(List<RpcExchange> exchanges) {
        ByteArrayOutputStream output = output();
        CsvWriter writer = writer(output);
        writer.writeRecord("request_id", "transport", "device_id", "method", "request_payload",
            "response_payload", "status", "error_message", "requested_at", "completed_at");
        for (RpcExchange exchange : exchanges) {
            writer.writeRecord(values(exchange.requestId(), exchange.transport(), exchange.deviceId(),
                exchange.method(), exchange.requestPayload(), exchange.responsePayload(),
                exchange.status(), exchange.errorMessage(), exchange.requestedAt(),
                exchange.completedAt()));
        }
        return close(writer, output);
    }

    private ByteArrayOutputStream output() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.write(0xEF);
        output.write(0xBB);
        output.write(0xBF);
        return output;
    }

    private CsvWriter writer(ByteArrayOutputStream output) {
        return CsvWriter.builder()
            .fieldSeparator(';')
            .lineDelimiter(LineDelimiter.CRLF)
            .build(output, StandardCharsets.UTF_8);
    }

    private byte[] close(CsvWriter writer, ByteArrayOutputStream output) {
        try {
            writer.close();
            return output.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Nie można zapisać eksportu CSV", ex);
        }
    }

    private List<String> values(Object... values) {
        return Arrays.stream(values)
            .map(value -> value == null ? "" : String.valueOf(value))
            .toList();
    }
}
