package com.revente.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI reventeOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Revente API")
                        .version("v1")
                        .description("""
                                Marketplace secundario de entradas.

                                **Cómo probar:** `POST /api/v1/auth/send-otp` con un teléfono \
                                (ej. `+51999888777`), luego `POST /api/v1/auth/login-with-phone` \
                                con el código `123456`. Copia el `token` y pulsa **Authorize**.""")
                        .contact(new Contact().name("Ricardo Retamozo").url("https://richidev.cloud")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
