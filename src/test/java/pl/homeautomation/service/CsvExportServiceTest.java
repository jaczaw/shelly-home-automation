package pl.homeautomation.service;

import org.junit.jupiter.api.Test;
import pl.homeautomation.persistence.DeviceStateHistoryRepository.StateHistoryEntry;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvExportServiceTest {
    @Test
    void shouldEscapeCsvValuesAndKeepPolishText() {
        byte[] csv = new CsvExportService().historyCsv(List.of(new StateHistoryEntry(
            1, "shelly-test", "switch:0", true, true,
            "topic;test", "{\"message\":\"cześć \\\"Shelly\\\"\"}",
            Instant.parse("2026-12-11T10:00:00Z"))));

        String text = new String(csv, StandardCharsets.UTF_8);

        assertThat(text).startsWith("\uFEFFid;device_id;");
        assertThat(text).contains("\"topic;test\"");
        assertThat(text).contains("\"\"message\"\"");
        assertThat(text).contains("cześć");
    }
}
