package pl.homeautomation.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Konfiguracja dokumentacji OpenAPI 3 udostępnianej przez springdoc-openapi.
 *
 * <p>Dokument JSON jest dostępny pod `/v3/api-docs`, a interfejs Swagger UI
 * pod `/swagger-ui.html`.</p>
 */
@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI shellyOpenApi() {
        return new OpenAPI()
            .info(new Info()
                .title("Shelly Home Automation API")
                .version("1.0.0")
                .description("""
                    REST API do sterowania przekaźnikiem Shelly Gen3 przez MQTT, HTTP RPC
                    i WebSocket RPC oraz do odczytu stanu i historii urządzenia.

                    Endpointy `/api/shelly/*` realizują sterowanie asynchroniczne przez MQTT,
                    `/api/shelly/rest/*` wysyłają synchroniczne żądania HTTP RPC, a
                    `/api/shelly/ws/*` korzystają z kanału WebSocket RPC.

                    API nie ma uwierzytelniania i nie obsługuje Digest Authentication Shelly.
                    Przeznaczone jest do pracy w zaufanej sieci lokalnej.
                    """))
            .servers(List.of(new Server()
                .url("http://localhost:8080")
                .description("Lokalna instancja aplikacji")));
    }
}
