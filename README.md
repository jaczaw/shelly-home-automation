# Shelly Home Automation

Przykładowy projekt: **Java 25 + Spring Boot 4.2.0 + Spring Integration 7.2.0 + HiveMQ MQTT Client + Mosquitto + Angular 20 + Material + Tailwind CSS + Shelly 1 Mini Gen3**.

Projekt demonstruje:
- sterowanie Shelly przez MQTT RPC;
- odbieranie odpowiedzi RPC z korelacją `requestId`, timeoutem i zapisem wyniku;
- sterowanie Shelly przez lokalny WebSocket RPC (`ws://<ip>/rpc`);
- trwałą historię zmian stanu urządzenia w PostgreSQL;
- REST API aplikacji Spring Boot;
- dokumentację OpenAPI 3 i interfejs Swagger UI;
- bezpośrednie sterowanie Shelly przez HTTP RPC;
- rozdzielenie kanału transportowego od logiki aplikacji;
- panel WWW (Angular 20, standalone components, Signals) do sterowania i podglądu danych.

## 1. Wymagania

- JDK 25
- Maven 3.9+
- Docker + Docker Compose
- Node.js 22 + npm 11 (tylko do pracy nad frontendem; obraz Dockera buduje go sam)
- Shelly 1 Mini Gen3 w tej samej sieci IP co broker i aplikacja

Sprawdź:
```bash
java -version
mvn -version
docker compose version
node --version
npm --version
```

## 2. Konfiguracja Shelly

### 2.1. Adres i identyfikator urządzenia

1. Podłącz Shelly do tej samej sieci co komputer z aplikacją.
2. W routerze ustaw stały adres IP lub rezerwację DHCP dla Shelly, np. `192.168.1.50`.
3. Otwórz panel WWW urządzenia pod `http://192.168.1.50`.
4. Odczytaj `id` urządzenia z **Settings → Device Information** lub przez RPC:
   ```bash
   curl http://192.168.1.50/rpc/Shelly.GetDeviceInfo
   ```
   Przykładowe `id`: `shelly1mini-a1b2c3d4e5f6`.

Jeśli firmware urządzenia wymusza HTTPS, użyj `https://` i opcji `-k` tylko
do testów z certyfikatem self-signed:
```bash
curl -k https://192.168.1.50/rpc/Shelly.GetDeviceInfo
```

### 2.2. Konfiguracja MQTT

W panelu WWW Shelly otwórz **Settings → Connectivity → MQTT** i ustaw:

1. Włącz **MQTT**.
2. **Server**: adres komputera/serwera z Mosquitto w sieci LAN, np.
   `192.168.1.20`. Nie wpisuj `localhost` — dla Shelly oznaczałoby to samo
   urządzenie.
3. **Port**: `1883`.
4. Nie włączaj uwierzytelniania MQTT — dołączony Mosquitto działa anonimowo
   wyłącznie do testów lokalnych.
5. Włącz **Enable RPC**.
6. Włącz **RPC status notifications** (`rpc_ntf`).
7. Opcjonalnie włącz **Generic status update** (`status_ntf`), jeśli chcesz
   otrzymywać pełny status na `<topic-prefix>/status/switch:0`.
8. Zapisz ustawienia i zrestartuj urządzenie, jeśli Shelly tego wymaga.

Domyślny **topic prefix** Shelly to jego Device ID. Jeśli w panelu ustawiono
własny prefiks, wprowadź identyczną wartość w `SHELLY_TOPIC_PREFIX`.

### 2.3. Konfiguracja WebSocket

WebSocket RPC jest dostępny domyślnie pod:

```text
ws://192.168.1.50/rpc
```

Nie ma osobnego przełącznika „Enable WebSocket” dla kanału inbound — wystarczy,
że urządzenie jest osiągalne z komputera z aplikacją. Nie myl tego z opcją
**Outbound WebSocket**, która służy do łączenia się Shelly z zewnętrznym
serwerem. Aplikacja sama otwiera połączenie do Shelly, więc nie trzeba
wystawiać żadnego portu na komputerze.

- Dla zwykłego HTTP używaj `ws://`.
- Przy HTTPS na Shelly użyj `wss://`; certyfikat self-signed wymaga wtedy
  zaufania w kliencie HTTP.
- Jeśli na urządzeniu włączono hasło, Shelly wymaga Digest Authentication
  również dla WebSocketu. Obecne demo nie obsługuje Digest, więc do testów
  w zaufanej sieci wyłącz hasło albo rozszerz klienta o Digest. Nie wyłączaj
  zabezpieczeń w sieci, której nie ufasz.

### 2.4. Weryfikacja połączeń

Sprawdź HTTP RPC:
```bash
curl -X POST http://192.168.1.50/rpc \
  -H 'Content-Type: application/json' \
  -d '{"id":1,"method":"Switch.GetStatus","params":{"id":0}}'
```

Sprawdź MQTT (z hosta, na którym działa Mosquitto). W pierwszym terminalu
nasłuchuj odpowiedzi na topicu `test/rpc`:
```bash
mosquitto_sub -h 192.168.1.20 -t 'test/rpc' -v
```

W drugim terminalu wyślij polecenie do urządzenia:
```bash
mosquitto_pub -h 192.168.1.20 -t '<device-id>/rpc' \
  -m '{"id":1,"src":"test","method":"Switch.GetStatus","params":{"id":0}}'
```

Odpowiedź powinna pojawić się w pierwszym terminalu na topicu `test/rpc`.
Powiadomienia o stanie można podejrzeć osobno:
```bash
mosquitto_sub -h 192.168.1.20 -t '<device-id>/events/rpc' -v
```

Sprawdź WebSocket, jeśli masz `websocat`:
```bash
websocat ws://192.168.1.50/rpc
{"id":1,"src":"test","method":"Switch.GetStatus","params":{"id":0}}
```

### 2.5. Mapowanie na zmienne aplikacji

| Ustawienie Shelly | Zmienna aplikacji |
| --- | --- |
| `id` z Device Information | `SHELLY_DEVICE_ID` |
| topic prefix z ustawień MQTT | `SHELLY_TOPIC_PREFIX` |
| numer przekaźnika, zwykle `0` (`switch:0`) | `SHELLY_SWITCH_ID` |
| adres IP urządzenia | `SHELLY_HTTP_BASE_URL` |
| endpoint WebSocket RPC | `SHELLY_WEBSOCKET_URL` |
| adres hosta z Mosquitto | `MQTT_HOST` |

Dla Shelly 1 Mini Gen3 przełącznik ma zwykle komponent `switch:0`, ale
konfiguracja pozwala zmienić `SHELLY_SWITCH_ID` np. dla urządzeń z wieloma
przekaźnikami.

## 3. Konfiguracja zmiennych `.env`

Skopiuj przykładowy plik i uzupełnij ustawienia:
```bash
cp .env.example .env
```

Docker Compose automatycznie odczytuje `.env` w celu podstawiania wartości
`${...}` w `compose.yaml`. Dodatkowo usługa Mosquitto ma `env_file: .env`,
więc zmienne są przekazywane do kontenera.

Najważniejsze zmienne dla całego stosu:
- `FRONTEND_PORT` (domyślnie `8081`) — port panelu WWW w przeglądarce;
- `BACKEND_PORT` (domyślnie `8080`) — port API, wystawiony tylko na `127.0.0.1`;
- `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`;
- `MQTT_PORT` oraz `MQTT_CLIENT_ID`;
- `SHELLY_DEVICE_ID`, `SHELLY_TOPIC_PREFIX`, `SHELLY_HTTP_BASE_URL`,
  `SHELLY_WEBSOCKET_URL`, `SHELLY_SWITCH_ID`, `SHELLY_RPC_TIMEOUT`.

`SHELLY_TOPIC_PREFIX` ustaw jawnie na prefiks topicu urządzenia. Wartość
`${SHELLY_DEVICE_ID}` nie jest rozwijana wewnątrz `.env`; jeśli urządzenie ma
własny prefiks, wpisz go bezpośrednio.

Plik `.env` jest wykluczony przez `.gitignore`; do repozytorium dodawaj tylko
`.env.example`.

**Ważne:** `env_file` nie konfiguruje automatycznie uwierzytelniania Mosquitto.
Dołączony broker nadal działa anonimowo, wyłącznie do lokalnych testów.
Zmienne `MQTT_HOST`, `SHELLY_*` służą aplikacji Java uruchamianej na hoście.
Compose nie ustawia ich w powłoce ani w procesie Javy uruchomionym poza Dockerem;
ustaw je w konfiguracji uruchomieniowej IDE lub załaduj `.env` narzędziem
takim jak `direnv`.

## 4. Uruchomienie całego stosu (Docker Compose)

Compose buduje i uruchamia cztery usługi: `postgres`, `mosquitto`, `backend`
oraz `frontend`.

```bash
docker compose up -d --build
docker compose ps
docker compose logs -f backend frontend
```

Po starcie:
- panel WWW: `http://localhost:${FRONTEND_PORT:-8081}`;
- API i Swagger UI są proxowane przez Nginx (`/api`, `/actuator`, `/v3/api-docs`, `/swagger-ui`);
- backend jest opcjonalnie dostępny lokalnie pod `http://127.0.0.1:${BACKEND_PORT:-8080}`;
- PostgreSQL: `localhost:${POSTGRES_PORT:-5432}`;
- Mosquitto: `localhost:${MQTT_PORT:-1883}`.

Frontend (Nginx) proxuje żądania do `http://backend:8080`, dlatego nie ma CORS
i nie trzeba konfigurować osobnego adresu API w przeglądarce.

Zatrzymanie stosu bez utraty danych:
```bash
docker compose down
```

`docker compose down -v` usuwa także wolumeny `postgres-data`, `mosquitto-data`
i `mosquitto-log`; używaj go tylko świadomie.

**Uwaga bezpieczeństwa:** dołączony Mosquitto ma `allow_anonymous true`, aby ułatwić lokalny test. Nie wystawiaj portu 1883 do Internetu ani niezaufanej sieci. W środowisku docelowym skonfiguruj użytkowników/hasła, ACL oraz TLS, a dostęp do portu ogranicz firewallem.

## 5. Konfiguracja aplikacji

Linux/macOS:
```bash
export SHELLY_DEVICE_ID="shelly1mini-XXXXXXXXXXXX"
export SHELLY_TOPIC_PREFIX="$SHELLY_DEVICE_ID"
export SHELLY_HTTP_BASE_URL="http://192.168.1.51"
export SHELLY_WEBSOCKET_URL="ws://192.168.1.51/rpc"
export MQTT_HOST="192.168.1.20"
export MQTT_PORT="1883"
```

Windows PowerShell:
```powershell
$env:SHELLY_DEVICE_ID = "shelly1mini-XXXXXXXXXXXX"
$env:SHELLY_TOPIC_PREFIX = $env:SHELLY_DEVICE_ID
$env:SHELLY_HTTP_BASE_URL = "http://192.168.1.51"
$env:SHELLY_WEBSOCKET_URL = "ws://192.168.1.51/rpc"
$env:MQTT_HOST = "192.168.1.20"
$env:MQTT_PORT = "1883"
```

- `MQTT_HOST` to adres hosta, na którym działa Mosquitto.
- `SHELLY_HTTP_BASE_URL` to adres IP urządzenia Shelly.
- `SHELLY_WEBSOCKET_URL` to opcjonalny adres WebSocket RPC, np. `ws://192.168.1.51/rpc`.
  Jeśli go pominiesz, zostanie wyliczony z `SHELLY_HTTP_BASE_URL`
  (`http` → `ws`, `https` → `wss`) i uzupełniony o `/rpc`.
- `SHELLY_DEVICE_ID` to identyfikator Shelly.
- `SHELLY_TOPIC_PREFIX` to prefiks MQTT urządzenia (domyślnie Device ID).

Uwaga: demonstracyjne klienty HTTP i WebSocket używają lokalnego RPC bez
uwierzytelniania. Shelly stosuje HTTP Digest Authentication (SHA-256), a nie
zwykłe Basic Authentication, również dla kanału WebSocket. Jeśli włączysz
ochronę hasłem urządzenia, przed użyciem endpointów `/api/shelly/rest/*` lub
`/api/shelly/ws/*` dodaj obsługę Digest. Nie wyłączaj uwierzytelniania w sieci,
której nie ufasz.

## 6. Uruchomienie aplikacji bez Dockera

Backend:
```bash
mvn clean test
mvn spring-boot:run
```

Aplikacja nasłuchuje na `http://localhost:8080`.

Frontend w trybie deweloperskim (osobny terminal):
```bash
cd frontend
npm ci
npm start
```

`ng serve` działa na `http://localhost:4200` i proxuje `/api`, `/actuator`,
`/v3/api-docs` oraz `/swagger-ui` do `http://localhost:8080` zgodnie z
`frontend/proxy.conf.json`. Dzięki temu w kodzie używane są ścieżki względne
(`/api/shelly/...`) w obu trybach: deweloperskim i produkcyjnym (Nginx).

Build produkcyjny i testy frontendu:
```bash
cd frontend
npm run build
npm test -- --watch=false --browsers=ChromeHeadless
```

## 7. Panel WWW (Angular 20)

Frontend znajduje się w katalogu `frontend/` i używa:
- Angular 20 ze standalone components, Signals i lazy loadingiem tras;
- Angular Material 20 (toolbar, karty, taby, tabele, dialogi, snackbar, spinner);
- Tailwind CSS 4 do layoutu, siatki i responsywności.
- trybu jasnego, ciemnego i systemowego przełączanego w nagłówku aplikacji;
  preferencja motywu jest zapisywana lokalnie w przeglądarce.

Trasy:
- `/dashboard` — stan urządzenia, sterowanie MQTT/HTTP/WebSocket i ostatnie wymiany RPC;
- `/history` — historia stanów z PostgreSQL;
- `/diagnostics` — stan `/actuator/health`, połączenia WebSocket i dokumentacji OpenAPI.

Struktura katalogów:
```
frontend/src/app/
  core/        modele, serwisy API, polling RPC, interceptory
  features/    dashboard, history, diagnostics
  shared/      komponenty wielokrotnego użytku (status-badge, json-viewer-dialog)
```

Docker buduje frontend w dwóch etapach (`node:22.12-alpine` → `nginx:stable-alpine`).
Nginx serwuje pliki statyczne, obsługuje deep-linki (`try_files ... /index.html`)
i proxuje API do backendu. Konfiguracja szablonu znajduje się w
`frontend/nginx/default.conf.template`, a adres backendu jest ustawiany zmienną
`BACKEND_URL` w `compose.yaml`.

## 8. REST API aplikacji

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

Ostatni odebrany stan (MQTT/WebSocket):
```bash
curl http://localhost:8080/api/shelly/status
```

Historia stanów z PostgreSQL:
```bash
curl "http://localhost:8080/api/shelly/history?limit=100"
```

Dostępność urządzenia na podstawie komunikatów online:
```bash
curl "http://localhost:8080/api/shelly/availability?range=24h"
curl "http://localhost:8080/api/shelly/availability?range=7d"
```

Diagnostyka urządzenia:
```bash
curl http://localhost:8080/api/shelly/device-info
curl http://localhost:8080/api/shelly/sys-status
curl http://localhost:8080/api/shelly/device-status
```

Panel diagnostyczny prezentuje m.in. model, firmware, MAC, uptime, adres IP,
RSSI WiFi, temperaturę, informację o wymaganym restarcie i licznik restartów,
jeśli dane urządzenie go raportuje.

Eksport danych do CSV:
```bash
curl -OJ "http://localhost:8080/api/shelly/history/export?limit=1000"
curl -OJ "http://localhost:8080/api/shelly/rpc/export?limit=1000"
```

Pliki są kodowane jako UTF-8 z BOM, używają separatora `;` i są gotowe do
otwarcia w arkuszach kalkulacyjnych. Maksymalny eksport obejmuje 10000 rekordów.

Strumień zdarzeń na żywo dla panelu WWW (SSE):
```bash
curl -N http://localhost:8080/api/shelly/events
```

Zdarzenia `state` informują o zmianie stanu urządzenia, `rpc` o utworzeniu
lub zakończeniu wymiany RPC, a `ws` o zmianie stanu połączenia WebSocket.
Po nawiązaniu połączenia klient otrzymuje bieżący snapshot i stan WebSocket.
Heartbeat jest wysyłany co 15 sekund, aby utrzymać połączenie przez Nginx.

Wynik konkretnego RPC (użyj `requestId` zwróconego przez POST `/on`, `/off`
lub `/status/request`):
```bash
curl http://localhost:8080/api/shelly/rpc/1764700000000001
```
Status wpisu RPC: `PENDING`, `COMPLETED`, `ERROR`, `TIMEOUT`,
`PUBLISH_FAILED` (MQTT) lub `SEND_FAILED` (WebSocket). Domyślny timeout
odpowiedzi to 8 sekund; zmień go przez `SHELLY_RPC_TIMEOUT`.

Sterowanie bezpośrednio przez HTTP RPC Shelly:
```bash
curl -X POST http://localhost:8080/api/shelly/rest/on
curl -X POST http://localhost:8080/api/shelly/rest/off
curl http://localhost:8080/api/shelly/rest/status
```

Sterowanie przez lokalny WebSocket Shelly:
```bash
curl -X POST http://localhost:8080/api/shelly/ws/on
curl -X POST http://localhost:8080/api/shelly/ws/off
curl -X POST http://localhost:8080/api/shelly/ws/status
curl http://localhost:8080/api/shelly/ws/connection
```

Endpointy `/ws/on`, `/ws/off` i `/ws/status` czekają na odpowiedź Shelly
(maksymalnie `SHELLY_RPC_TIMEOUT`). Zwracają `RpcResult` z polami
`requestId`, `status`, `response`, `error`, `completedAt`:
- `200` — odpowiedź odebrana (`COMPLETED`),
- `502` — Shelly zwrócił błąd RPC (`ERROR`),
- `504` — przekroczono timeout (`TIMEOUT`),
- `503` — brak połączenia lub błąd wysyłki (`SEND_FAILED`).

Każda wymiana jest też zapisana w `rpc_exchange` i dostępna przez
`GET /api/shelly/rpc/{requestId}`. `GET /api/shelly/ws/connection` pokazuje
stan połączenia, adres URL i ostatni błąd.

Kontrola zdrowia aplikacji:
```bash
curl http://localhost:8080/actuator/health
```

### 8.1. Dokumentacja OpenAPI 3 i Swagger UI

Projekt używa `springdoc-openapi-starter-webmvc-ui` 3.2.1, zgodnego ze
Spring Boot 4.2 i Jacksonem 3. Dokumentacja generowana jest z adnotacji
OpenAPI 3 umieszczonych w interfejsie `pl.homeautomation.rest.ShellyApi`,
który implementuje `ShellyController`.

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Dokument JSON OpenAPI 3: `http://localhost:8080/v3/api-docs`
- Dokument YAML: `http://localhost:8080/v3/api-docs.yaml`

Interfejs `ShellyApi` zawiera mapowania endpointów oraz opisy operacji,
parametrów, modeli i kodów odpowiedzi. `ShellyController` pozostaje cienką
warstwą delegującą do `ShellyService`, bez duplikowania adnotacji dokumentacji.

Aby odświeżyć dokument po zmianie API, wystarczy zrestartować aplikację.
Testy `mvn test` nie wymagają uruchomionego Swagger UI.

## 9. Ważne informacje o protokole Shelly

Gen2/Gen3 używa RPC w JSON. MQTT topics:
- polecenia do urządzenia: `<topic-prefix>/rpc`
- odpowiedzi: `<src>/rpc`, gdzie `src` jest wartością z ramki RPC
- powiadomienia: `<topic-prefix>/events/rpc`
- online/LWT: `<topic-prefix>/online`
- pełny status komponentu (jeśli `status_ntf` włączone): `<topic-prefix>/status/switch:0`

Aplikacja subskrybuje `<mqtt-client-id>/rpc`, `<topic-prefix>/events/rpc`, `<topic-prefix>/online` oraz `<topic-prefix>/status/switch:0`.

Wysłanie wiadomości MQTT z QoS 1 oznacza dostarczenie co najmniej raz, a nie gwarancję dokładnie jednego wykonania. Dlatego sterowanie używa jawnego `Switch.Set(on=true/false)`, a nie `Switch.Toggle`.

Endpoint MQTT `/on` i `/off` zwraca HTTP 202 po opublikowaniu polecenia do brokera. To nie jest równoznaczne z potwierdzeniem wykonania polecenia przez Shelly. Odpowiedzi RPC są odbierane na `<client-id>/rpc` i korelowane po `id` z żądaniem. Wynik odczytasz przez `GET /api/shelly/rpc/{requestId}`. Powiadomienia o zmianie stanu są odbierane na `<topic-prefix>/events/rpc` (i opcjonalnie `status/switch:0`).

Kanał WebSocket działa pod `ws://<ip-shelly>/rpc` (lub `wss://` przy HTTPS).
Aplikacja wysyła ramki z `src` równym `MQTT_CLIENT_ID`, koreluje odpowiedzi po
`id` i po połączeniu wysyła początkowy `Switch.GetStatus`, aby urządzenie
zaczęło przysyłać powiadomienia. Ramki `NotifyStatus`/`NotifyEvent` aktualizują
`GET /api/shelly/status` i trafiają do historii z topicem `websocket`. Klient
otwiera połączenie już przy starcie aplikacji (nie dopiero przy pierwszym
poleceniu), utrzymuje jedno połączenie i ponawia je po zerwaniu z narastającym
opóźnieniem. Dzięki temu `GET /api/shelly/ws/connection` pokazuje
`connected: true` także wtedy, gdy użytkownik nie wysłał jeszcze żadnego
polecenia.

## 10. PostgreSQL i trwałość danych

Compose uruchamia PostgreSQL 17 z wolumenem `postgres-data`. Schemat tabel
`device_state_history` i `rpc_exchange` jest inicjalizowany przez `schema.sql`.
Historia stanów przechowuje identyfikator urządzenia, komponent, `output`,
`online`, topic źródłowy (MQTT lub `websocket`), surowy payload i czas odebrania.
Tabela `rpc_exchange` przechowuje żądania i odpowiedzi RPC, transport
(`MQTT`/`WEBSOCKET`), status, błąd oraz znaczniki czasu.
Dane pozostają po restarcie kontenerów dzięki wolumenowi Docker. Usunięcie
wolumenu `postgres-data` usuwa bazę. Hasło z `.env.example` jest demonstracyjne.

## 11. Ograniczenia demonstratora

- Historia stanu jest zapisywana dla komunikatów `online` oraz ramek MQTT/WebSocket zawierających pole `output`.
- Oczekiwanie na odpowiedź RPC działa w pamięci procesu; po restarcie aplikacji nierozstrzygnięte wywołania pozostają w bazie ze statusem `PENDING` i nie są automatycznie wznawiane. Dotyczy to także WebSocketu.
- Nie ma uwierzytelniania REST ani panelu WWW. Aplikacja jest przeznaczona do zaufanej sieci LAN; nie wystawiaj portu frontendu do Internetu. Klienty HTTP i WebSocket nie obsługują Digest Authentication.
- Panel WWW nie przechowuje ustawień urządzenia w przeglądarce; wszystkie dane pobiera z API backendu.
- Mosquitto jest skonfigurowany do lokalnych testów bez uwierzytelniania.
- MQTT, HTTP i WebSocket są alternatywnymi transportami; nie używaj jednocześnie kilku niezależnych systemów do sterowania tym samym przekaźnikiem bez uzgodnienia źródła prawdy. Ostatnia ramka stanu wygrywa w `GET /api/shelly/status`.
- Dla `wss://` z certyfikatem self-signed trzeba skonfigurować zaufanie w `HttpClient`; w prostym scenariuszu lokalnym używaj `ws://`.
- Harmonogramy i logikę „po zmroku / o świcie” najlepiej wykonywać lokalnie w Shelly lub w niezależnym kontrolerze automatyki, aby działały także przy wyłączonej aplikacji Java.

## 12. Dokumentacja

- Spring Integration MQTT: https://docs.spring.io/spring-integration/reference/mqtt.html
- Spring Boot 4.2: https://spring.io/blog/2026/11/19/spring-boot-4-2-0-available-now/
- springdoc-openapi (OpenAPI 3 i Swagger UI): https://springdoc.org/
- Angular: https://angular.dev/
- Angular Material: https://material.angular.dev/
- Tailwind CSS: https://tailwindcss.com/
- Shelly RPC Channels (HTTP/WebSocket/MQTT): https://shelly-api-docs.shelly.cloud/gen2/General/RPCChannels/
- Shelly Authentication (Digest): https://shelly-api-docs.shelly.cloud/gen2/General/Authentication/
- Shelly MQTT: https://shelly-api-docs.shelly.cloud/gen2/ComponentsAndServices/Mqtt/
- Shelly Notifications: https://shelly-api-docs.shelly.cloud/gen2/General/Notifications/
