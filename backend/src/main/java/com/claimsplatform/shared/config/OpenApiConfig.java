package com.claimsplatform.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Dev-only OpenAPI 3 specification metadata and Bearer JWT security scheme for Swagger UI (Ticket 033).
 */
@Configuration
@Profile("dev")
public class OpenApiConfig {

	public static final String BEARER_SCHEME_NAME = "bearerAuth";

	@Bean
	public OpenAPI claimsPlatformOpenApi() {
		return new OpenAPI()
				.info(new Info()
						.title("Claims Management Platform API")
						.version("1.0.0")
						.description("Code-first REST API specification for the Claims Management Platform (dev profile only)."))
				.addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME_NAME))
				.components(new Components()
						.addSecuritySchemes(
								BEARER_SCHEME_NAME,
								new SecurityScheme()
										.name(BEARER_SCHEME_NAME)
										.type(SecurityScheme.Type.HTTP)
										.scheme("bearer")
										.bearerFormat("JWT")
						));
	}
}
