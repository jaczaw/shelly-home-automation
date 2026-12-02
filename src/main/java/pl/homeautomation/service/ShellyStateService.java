package pl.homeautomation.service;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;


@Service
public class ShellyStateService {

    private static final Pattern OUTPUT_PAYLOAD =
            Pattern.compile("\"output\"\\s*:\\s*(true|false)");

    private final AtomicReference<Boolean> output = new AtomicReference<>();
    private final AtomicReference<Boolean> online = new AtomicReference<>();
    private final AtomicReference<String> lastMessage = new AtomicReference<>();
    private final AtomicReference<String> lastTopic = new AtomicReference<>();
    private final AtomicReference<Instant> lastUpdate = new AtomicReference<>();

    public void acceptMqttMessage(String topic, String payload, String rpcResponseTopic) {
        lastMessage.set(payload);
        lastTopic.set(topic);
        lastUpdate.set(Instant.now());

        if (topic.endsWith("/online")) {
            online.set(Boolean.parseBoolean(payload.trim()));
            return;
        }

        // NotifyStatus / status/switch:0: stan wyjścia może być pełnym
        // snapshotem albo deltą. Aktualizujemy go tylko, gdy output występuje.
        Matcher matcher = OUTPUT_PAYLOAD.matcher(payload);
        if (matcher.find()) {
            output.set(Boolean.parseBoolean(matcher.group(1)));
        }

        // Odpowiedzi RPC są zachowywane w lastMessage; nie należy mylić
        // potwierdzenia publikacji z faktycznym stanem przekaźnika.
    }

    public ShellySnapshot snapshot() {
        return new ShellySnapshot(
                output.get(),
                online.get(),
                lastTopic.get(),
                lastMessage.get(),
                lastUpdate.get()
        );
    }

    public record ShellySnapshot(
            Boolean output,
            Boolean online,
            String lastTopic,
            String lastMessage,
            Instant lastUpdate
    ) {}
}
