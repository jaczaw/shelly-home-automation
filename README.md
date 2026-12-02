# Shelly Home Automation

Przykładowy projekt: **Java 25 + Spring Boot 4.2.0 + Spring Integration 7.2.0 + HiveMQ MQTT Client + Mosquitto + Shelly 1 Mini Gen3**.

Projekt demonstruje:
- sterowanie Shelly przez MQTT RPC;
- odbieranie odpowiedzi RPC z korelacją `requestId`, timeoutem i zapisem wyniku;
- trwałą historię zmian stanu urządzenia w PostgreSQL;
- REST API aplikacji Spring Boot;
- bezpośrednie sterowanie Shelly przez HTTP RPC;
- rozdzielenie kanału transportowego od logiki aplikacji.

## 1. Wymagania

- JDK 25
- Maven 3.9+
- Docker + Docker Compose
- Shelly 1 Mini Gen3 w tej samej sieci IP co broker i aplikacja

Sprawdź:
```bash
java -version
mvn -version
docker compose version
```

## 2. Konfiguracja Shelly

W interfejsie WWW Shelly:

1. Otwórz ustawienia MQTT.
2. Włącz MQTT.
3. Ustaw adres brokera, np. `192.168.1.20` (adres komputera/serwera, na którym działa Docker), port `1883`.
4. Włącz `Enable RPC`.
5. Upewnij się, że `RPC status notifications` (`rpc_ntf`) jest włączone.
6. Opcjonalnie włącz `Generic status update` (`status_ntf`), jeśli chcesz otrzymywać pełny status na `status/switch:0`.
7. Zapisz ustawienia i zrestartuj urządzenie, jeśli Shelly tego wymaga.

Domyślny topic prefix Shelly to jego Device ID. Jeśli ustawiono własny `topic_prefix`, ustaw identyczną wartość w `SHELLY_TOPIC_PREFIX`.

Identyfikator urządzenia znajdziesz w Device Information. Dla Shelly 1 Mini Gen3 przełącznik ma zwykle komponent `switch:0`, ale konfiguracja pozwala zmienić `SHELLY_SWITCH_ID`.

## 3. Konfiguracja zmiennych `.env`

Skopiuj przykładowy plik i uzupełnij ustawienia:
```bash
cp .env.example .env
```

Docker Compose automatycznie odczytuje `.env` w celu podstawiania wartości
`${...}` w `compose.yaml`. Dodatkowo usługa Mosquitto ma `env_file: .env`,
więc zmienne są przekazywane do kontenera.

Plik `.env` jest wykluczony przez `.gitignore`; do repozytorium dodawaj tylko
`.env.example`.

**Ważne:** `env_file` nie konfiguruje automatycznie uwierzytelniania Mosquitto.
Dołączony broker nadal działa anonimowo, wyłącznie do lokalnych testów.
Zmienne `MQTT_HOST`, `SHELLY_*` służą aplikacji Java uruchamianej na hoście.
Compose nie ustawia ich w powłoce ani w procesie Javy uruchomionym poza Dockerem;
ustaw je w konfiguracji uruchomieniowej IDE lub załaduj `.env` narzędziem
takim jak `direnv`.

## 4. Uruchomienie brokera MQTT

W katalogu projektu:
```bash
docker compose up -d
docker compose ps
docker compose logs -f mosquitto
```

**Uwaga bezpieczeństwa:** dołączony Mosquitto ma `allow_anonymous true`, aby ułatwić lokalny test. Nie wystawiaj portu 1883 do Internetu ani niezaufanej sieci. W środowisku docelowym skonfiguruj użytkowników/hasła, ACL oraz TLS, a dostęp do portu ogranicz firewallem.

## 5. Konfiguracja aplikacji

Linux/macOS:
```bash
export SHELLY_DEVICE_ID="shelly1mini-XXXXXXXXXXXX"
export SHELLY_TOPIC_PREFIX="$SHELLY_DEVICE_ID"
export SHELLY_HTTP_BASE_URL="http://192.168.1.51"
export MQTT_HOST="192.168.1.20"
export MQTT_PORT="1883"
```

Windows PowerShell:
```powershell
$env:SHELLY_DEVICE_ID = "shelly1mini-XXXXXXXXXXXX"
$env:SHELLY_TOPIC_PREFIX = $env:SHELLY_DEVICE_ID
$env:SHELLY_HTTP_BASE_URL = "http://192.168.1.51"
$env:MQTT_HOST = "192.168.1.20"
$env:MQTT_PORT = "1883"
```

- `MQTT_HOST` to adres hosta, na którym działa Mosquitto.
- `SHELLY_HTTP_BASE_URL` to adres IP urządzenia Shelly.
- `SHELLY_DEVICE_ID` to identyfikator Shelly.
- `SHELLY_TOPIC_PREFIX` to prefiks MQTT urządzenia (domyślnie Device ID).

Uwaga: demonstracyjny klient HTTP używa lokalnego RPC bez uwierzytelniania.
Shelly stosuje HTTP Digest Authentication, a nie zwykłe Basic Authentication.
Jeśli włączysz ochronę hasłem urządzenia, przed użyciem endpointów `/api/shelly/rest/*`
dodaj obsługę Digest (np. przez klienta Apache HttpComponents skonfigurowanego
w `RestClient`). Nie wyłączaj uwierzytelniania w sieci, której nie ufasz.

## 6. Uruchomienie aplikacji

```bash
mvn clean test
mvn spring-boot:run
```

Aplikacja nasłuchuje na `http://localhost:8080`.

## 7. REST API aplikacji

Włączenie przez MQTT:
```bash
curl -X POST http://localhost:8080/api/shelly/on
```

Wyłączenie przez MQTT:
```bash
curl -X POST http://localhost:8080/api/shelly/off
```

Zażądanie statusu przez MQTT:
```bash
curl -X POST http://localhost:8080/api/shelly/status/request
```

Ostatni odebrany stan MQTT:
```bash
curl http://localhost:8080/api/shelly/status
```

Historia stanów z PostgreSQL:
```bash
curl "http://localhost:8080/api/shelly/history?limit=100"
```

Wynik konkretnego RPC (użyj `requestId` zwróconego przez POST `/on`, `/off`
lub `/status/request`):
```bash
curl http://localhost:8080/api/shelly/rpc/1764700000000001
```
Status wpisu RPC: `PENDING`, `COMPLETED`, `ERROR`, `TIMEOUT` lub `PUBLISH_FAILED`.
Domyślny timeout odpowiedzi to 8 sekund; zmień go przez `SHELLY_RPC_TIMEOUT`.

Sterowanie bezpośrednio przez HTTP RPC Shelly:
```bash
curl -X POST http://localhost:8080/api/shelly/rest/on
curl -X POST http://localhost:8080/api/shelly/rest/off
curl http://localhost:8080/api/shelly/rest/status
```

Kontrola zdrowia aplikacji:
```bash
curl http://localhost:8080/actuator/health
```

## 8. Ważne informacje o protokole Shelly

Gen2/Gen3 używa RPC w JSON. MQTT topics:
- polecenia do urządzenia: `<topic-prefix>/rpc`
- odpowiedzi: `<src>/rpc`, gdzie `src` jest wartością z ramki RPC
- powiadomienia: `<topic-prefix>/events/rpc`
- online/LWT: `<topic-prefix>/online`
- pełny status komponentu (jeśli `status_ntf` włączone): `<topic-prefix>/status/switch:0`

Aplikacja subskrybuje `<mqtt-client-id>/rpc`, `<topic-prefix>/events/rpc`, `<topic-prefix>/online` oraz `<topic-prefix>/status/switch:0`.

Wysłanie wiadomości MQTT z QoS 1 oznacza dostarczenie co najmniej raz, a nie gwarancję dokładnie jednego wykonania. Dlatego sterowanie używa jawnego `Switch.Set(on=true/false)`, a nie `Switch.Toggle`.

Endpoint MQTT `/on` i `/off` zwraca HTTP 202 po opublikowaniu polecenia do brokera. To nie jest równoznaczne z potwierdzeniem wykonania polecenia przez Shelly. Odpowiedzi RPC są odbierane na `<client-id>/rpc` i korelowane po `id` z żądaniem. Wynik odczytasz przez `GET /api/shelly/rpc/{requestId}`. Powiadomienia o zmianie stanu są odbierane na `<topic-prefix>/events/rpc` (i opcjonalnie `status/switch:0`).

## 9. PostgreSQL i trwałość danych

Compose uruchamia PostgreSQL 17 z wolumenem `postgres-data`. Schemat tabel
`device_state_history` i `rpc_exchange` jest inicjalizowany przez `schema.sql`.
Historia stanów przechowuje identyfikator urządzenia, komponent, `output`,
`online`, topic MQTT, surowy payload i czas odebrania. Tabela `rpc_exchange`
przechowuje żądania i odpowiedzi RPC, status, błąd oraz znaczniki czasu.
Dane pozostają po restarcie kontenerów dzięki wolumenowi Docker. Usunięcie
wolumenu `postgres-data` usuwa bazę. Hasło z `.env.example` jest demonstracyjne.

## 10. Ograniczenia demonstratora

- Historia stanu jest zapisywana dla komunikatów `online` oraz MQTT zawierających pole `output`.
- Oczekiwanie na odpowiedź RPC działa w pamięci procesu; po restarcie aplikacji nierozstrzygnięte wywołania pozostają w bazie ze statusem `PENDING` i nie są automatycznie wznawiane.
- Nie ma uwierzytelniania REST.
- Mosquitto jest skonfigurowany do lokalnych testów bez uwierzytelniania.
- HTTP RPC jest pokazany jako alternatywny transport; nie używaj jednocześnie kilku niezależnych systemów do sterowania tym samym przekaźnikiem bez uzgodnienia źródła prawdy.
- Harmonogramy i logikę „po zmroku / o świcie” najlepiej wykonywać lokalnie w Shelly lub w niezależnym kontrolerze automatyki, aby działały także przy wyłączonej aplikacji Java.

## 11. Dokumentacja

- Spring Integration MQTT: https://docs.spring.io/spring-integration/reference/mqtt.html
- Spring Boot 4.2: https://spring.io/blog/2026/11/19/spring-boot-4-2-0-available-now/
- Shelly RPC Channels: https://shelly-api-docs.shelly.cloud/gen2/General/RPCChannels/
- Shelly MQTT: https://shelly-api-docs.shelly.cloud/gen2/ComponentsAndServices/Mqtt/
- Shelly Notifications: https://shelly-api-docs.shelly.cloud/gen2/General/Notifications/
