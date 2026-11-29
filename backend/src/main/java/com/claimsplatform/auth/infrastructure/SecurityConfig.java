package com.claimsplatform.auth.infrastructure;

import com.claimsplatform.shared.config.AppProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stateless JWT resource-server security configuration with role mapping and explicit CORS (ADR-0004).
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

	public static final int MIN_JWT_SECRET_BYTES = 32;

	@Bean
	public SecretKey jwtSecretKey(AppProperties appProperties) {
		String secret = appProperties.jwt() != null ? appProperties.jwt().secret() : null;
		return createHmacSecretKey(secret);
	}

	public static SecretKey createHmacSecretKey(String secret) {
		if (secret == null || secret.isBlank()) {
			throw new IllegalStateException(
					"APP_JWT_SECRET must be configured and at least " + MIN_JWT_SECRET_BYTES + " UTF-8 bytes long for HS256."
			);
		}
		byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
		if (keyBytes.length < MIN_JWT_SECRET_BYTES) {
			throw new IllegalStateException(
					"APP_JWT_SECRET must be at least " + MIN_JWT_SECRET_BYTES
							+ " UTF-8 bytes long for HS256 (configured length: " + keyBytes.length + " bytes)."
			);
		}
		return new SecretKeySpec(keyBytes, "HmacSHA256");
	}

	@Bean
	public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
	}

	@Bean
	public JwtDecoder jwtDecoder(SecretKey jwtSecretKey, AppProperties appProperties) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
				.macAlgorithm(MacAlgorithm.HS256)
				.build();
		String issuer = appProperties.jwt() != null ? appProperties.jwt().issuer() : "claims-platform";
		decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
		return decoder;
	}

	@Bean
	public JwtAuthenticationConverter jwtAuthenticationConverter() {
		JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
		authoritiesConverter.setAuthoritiesClaimName("roles");
		authoritiesConverter.setAuthorityPrefix("ROLE_");

		JwtAuthenticationConverter authenticationConverter = new JwtAuthenticationConverter();
		authenticationConverter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
		return authenticationConverter;
	}

	@Bean
	public CorsConfigurationSource corsConfigurationSource(AppProperties appProperties) {
		List<String> allowedOrigins = appProperties.cors() != null
				? appProperties.cors().allowedOriginList()
				: List.of();
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(allowedOrigins);
		configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
		configuration.setExposedHeaders(List.of("Location", "Content-Disposition"));
		configuration.setAllowCredentials(false);
		configuration.setMaxAge(3600L);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);
		return source;
	}

	@Bean
	public ProblemDetailAuthenticationEntryPoint problemDetailAuthenticationEntryPoint(JsonMapper jsonMapper) {
		return new ProblemDetailAuthenticationEntryPoint(jsonMapper);
	}

	@Bean
	public ProblemDetailAccessDeniedHandler problemDetailAccessDeniedHandler(JsonMapper jsonMapper) {
		return new ProblemDetailAccessDeniedHandler(jsonMapper);
	}

	@Bean
	public SecurityFilterChain securityFilterChain(
			HttpSecurity http,
			Environment environment,
			JwtAuthenticationConverter jwtAuthenticationConverter,
			CorsConfigurationSource corsConfigurationSource,
			ProblemDetailAuthenticationEntryPoint authenticationEntryPoint,
			ProblemDetailAccessDeniedHandler accessDeniedHandler
	) throws Exception {
		boolean devProfileActive = environment.acceptsProfiles(Profiles.of("dev"));
		boolean apiDocsEnabled = devProfileActive
				&& environment.getProperty("springdoc.api-docs.enabled", Boolean.class, false);
		boolean swaggerUiEnabled = devProfileActive
				&& environment.getProperty("springdoc.swagger-ui.enabled", Boolean.class, false);

		return http
				.csrf(AbstractHttpConfigurer::disable)
				.cors(cors -> cors.configurationSource(corsConfigurationSource))
				.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.exceptionHandling(ex -> ex
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler))
				.oauth2ResourceServer(oauth2 -> oauth2
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler)
						.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
				.authorizeHttpRequests(auth -> {
					auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
					auth.requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll();
					auth.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll();
					if (apiDocsEnabled) {
						auth.requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**").permitAll();
					}
					if (swaggerUiEnabled) {
						auth.requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**").permitAll();
					}
					auth.requestMatchers("/api/management/dashboard", "/api/management/liability-exposure").hasRole("MANAGER");
					auth.requestMatchers("/api/management/workload", "/api/management/performance").hasAnyRole("OFFICER", "MANAGER");
					auth.requestMatchers("/api/management/**").hasRole("MANAGER");
					auth.requestMatchers("/api/assignments/**").hasAnyRole("OFFICER", "MANAGER");
					auth.requestMatchers("/api/users/officers").hasRole("MANAGER");
					auth.anyRequest().authenticated();
				})
				.build();
	}
}
