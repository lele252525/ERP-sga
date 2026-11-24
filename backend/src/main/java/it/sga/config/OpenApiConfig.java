package it.sga.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Contratto delle API pubblicato su {@code /v3/api-docs} (Swagger UI: {@code /swagger-ui.html}).
 * È il riferimento per qualunque client: il backend non dipende da una specifica interfaccia.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI sgaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("SGA – Sistema Gestionale Aziendale")
                        .version("v1")
                        .description("""
                                API REST del gestionale.

                                **Accesso**: `POST /api/auth/login` restituisce un token da inviare in ogni richiesta \
                                con `Authorization: Bearer <token>`. `GET /api/auth/me` restituisce le aziende \
                                accessibili e, per ognuna, ruolo e permessi per modulo (NESSUNO, LETTURA, SCRITTURA).

                                **Azienda**: le API dei dati richiedono l'header `X-Tenant-ID` con il codice \
                                dell'azienda (facoltativo se l'utente ne ha una sola).

                                **Errori**: RFC 9457 (`application/problem+json`) con `title`, `detail` e un \
                                `codice` stabile (es. `SESSIONE_SCADUTA`, `PERMESSO_NEGATO`, `DATI_NON_VALIDI`)."""))
                .components(new Components()
                        .addSecuritySchemes("token", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .description("Token ottenuto da POST /api/auth/login"))
                        .addSecuritySchemes("azienda", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-Tenant-ID")
                                .description("Codice dell'azienda su cui operare")))
                .addSecurityItem(new SecurityRequirement().addList("token").addList("azienda"));
    }
}
