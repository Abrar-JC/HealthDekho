package com.healthdekho.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI (http://localhost:8080/swagger-ui.html).
 * Adds an "Authorize" button where you paste the JWT token from /api/auth/login.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "HealthDekho API", version = "1.0",
                description = "Insurance Policy Management & AI Recommendation System"),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
