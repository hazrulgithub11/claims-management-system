package com.claimsplatform.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.auth.application.JwtTokenService;
import com.claimsplatform.users.domain.UserRole;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Instant;
import java.util.List;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

class SecurityConfigIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JwtTokenService jwtTokenService;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void missingTokenReturns401ProblemDetailJson() throws Exception {
		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Bearer")))
				.andExpect(jsonPath("$.type").value("https://claims-platform.local/problems/unauthenticated"))
				.andExpect(jsonPath("$.title").value("Unauthorized"))
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.instance").value("/api/auth/me"))
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void invalidSignatureAndMalformedTokensReturn401ProblemDetailJson() throws Exception {
		mockMvc.perform(get("/api/auth/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer not-a-valid-jwt"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

		SecretKey wrongKey = SecurityConfig.createHmacSecretKey("different-secret-key-with-at-least-32-bytes");
		JwtEncoder wrongEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(wrongKey));
		Instant now = Instant.now();
		String badSignatureToken = wrongEncoder.encode(JwtEncoderParameters.from(
				JwsHeader.with(MacAlgorithm.HS256).build(),
				JwtClaimsSet.builder()
						.issuer("claims-platform")
						.subject("1")
						.claim("email", "claimant@example.test")
						.claim("name", "Claimant")
						.claim("roles", List.of("CLAIMANT"))
						.issuedAt(now)
						.expiresAt(now.plusSeconds(600))
						.build()
		)).getTokenValue();

		mockMvc.perform(get("/api/auth/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + badSignatureToken))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void expiredTokenReturns401ProblemDetailJson() throws Exception {
		Instant past = Instant.now().minusSeconds(600);
		String expiredToken = jwtEncoder.encode(JwtEncoderParameters.from(
				JwsHeader.with(MacAlgorithm.HS256).build(),
				JwtClaimsSet.builder()
						.issuer("claims-platform")
						.subject("1")
						.claim("email", "claimant@example.test")
						.claim("name", "Claimant")
						.claim("roles", List.of("CLAIMANT"))
						.issuedAt(past.minusSeconds(600))
						.expiresAt(past)
						.build()
		)).getTokenValue();

		mockMvc.perform(get("/api/auth/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void roleBasedUrlRulesReturn403ProblemDetailForDisallowedRoles() throws Exception {
		String claimantToken = jwtTokenService.issue(10L, "claimant@example.test", "Claimant", UserRole.CLAIMANT)
				.accessToken();
		String officerToken = jwtTokenService.issue(20L, "officer@example.test", "Officer", UserRole.OFFICER)
				.accessToken();
		String managerToken = jwtTokenService.issue(30L, "manager@example.test", "Manager", UserRole.MANAGER)
				.accessToken();

		// Claimant hitting manager dashboard -> 403 FORBIDDEN ProblemDetail
		mockMvc.perform(get("/api/management/dashboard")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + claimantToken))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("https://claims-platform.local/problems/forbidden"))
				.andExpect(jsonPath("$.title").value("Forbidden"))
				.andExpect(jsonPath("$.status").value(403))
				.andExpect(jsonPath("$.instance").value("/api/management/dashboard"))
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// Claimant hitting assignments queue or management workload -> 403
		mockMvc.perform(get("/api/assignments/queue")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + claimantToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		mockMvc.perform(get("/api/management/workload")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + claimantToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// Officer hitting manager-only endpoints -> 403
		mockMvc.perform(get("/api/management/dashboard")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + officerToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		mockMvc.perform(get("/api/management/liability-exposure")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + officerToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		mockMvc.perform(get("/api/users/officers")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + officerToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// Allowed roles pass security and reach registered management controllers -> 200 OK
		mockMvc.perform(get("/api/management/workload")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + officerToken))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/management/dashboard")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
				.andExpect(status().isOk());
	}

	@Test
	void corsPreflightAllowsConfiguredOriginAndRejectsUnknownOrigin() throws Exception {
		mockMvc.perform(options("/api/claims")
						.header(HttpHeaders.ORIGIN, "http://localhost:5173")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("POST")));

		mockMvc.perform(options("/api/claims")
						.header(HttpHeaders.ORIGIN, "https://untrusted.example")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
				.andExpect(status().isForbidden())
				.andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
	}

	@Test
	void bcryptPasswordEncoderBeanIsConfigured() {
		String hash = passwordEncoder.encode("StrongPassword123!");
		assertThat(hash).startsWith("$2a$10$");
		assertThat(passwordEncoder.matches("StrongPassword123!", hash)).isTrue();
		assertThat(passwordEncoder.matches("WrongPassword", hash)).isFalse();
	}

	@Test
	void openApiAndSwaggerUiAreNotExposedOutsideDevProfile() throws Exception {
		// Unauthenticated callers are rejected with 401 ProblemDetail (not permitted publicly).
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

		mockMvc.perform(get("/swagger-ui.html"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

		// Even with a valid token, springdoc endpoints are disabled outside the dev profile (404).
		String managerToken = jwtTokenService.issue(30L, "manager@example.test", "Manager", UserRole.MANAGER)
				.accessToken();
		mockMvc.perform(get("/v3/api-docs")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
				.andExpect(status().isNotFound());
	}
}
