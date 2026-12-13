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

                                **Cómo probar:** `POST /api/v1/auth/email/send-code` con cualquier correo \
                                y luego `POST /api/v1/auth/email/login` con el código `123456` (demo). \
                                Copia el `token` y pulsa **Authorize**. El catálogo (`GET /api/v1/events`) es público. \
                                Para probar como administrador entra con `admin@revente.com`.""")
                        .contact(new Contact().name("Ricardo Retamozo").url("https://richidev.cloud")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
