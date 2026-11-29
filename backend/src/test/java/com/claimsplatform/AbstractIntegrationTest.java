package com.claimsplatform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.auth.api.dto.LoginResponse;
import com.claimsplatform.auth.api.dto.UserResponse;
import com.claimsplatform.auth.application.JwtTokenService;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import com.claimsplatform.users.infrastructure.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

	@ServiceConnection
	protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
			DockerImageName.parse("postgres:17-alpine")
	);

	static {
		POSTGRES.start();
	}

	@Autowired
	private MockMvc helperMockMvc;

	@Autowired
	private JsonMapper helperJsonMapper;

	@Autowired
	private UserRepository helperUserRepository;

	@Autowired
	private PasswordEncoder helperPasswordEncoder;

	@Autowired
	private JwtTokenService helperJwtTokenService;

	@Autowired
	private Clock helperClock;

	protected UserResponse registerClaimant(String name, String email, String password) throws Exception {
		String body = helperJsonMapper.writeValueAsString(Map.of(
				"name", name,
				"email", email,
				"password", password
		));
		MvcResult result = helperMockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn();
		return helperJsonMapper.readValue(result.getResponse().getContentAsString(), UserResponse.class);
	}

	protected User createUser(String name, String email, String rawPassword, UserRole role) {
		User user = new User(
				name,
				email,
				helperPasswordEncoder.encode(rawPassword),
				role,
				Instant.now(helperClock)
		);
		return helperUserRepository.saveAndFlush(user);
	}

	protected User createInactiveUser(String name, String email, String rawPassword, UserRole role) {
		User user = new User(
				name,
				email,
				helperPasswordEncoder.encode(rawPassword),
				role,
				Instant.now(helperClock)
		);
		user.deactivate();
		return helperUserRepository.saveAndFlush(user);
	}

	protected String loginAndGetToken(String email, String password) throws Exception {
		String body = helperJsonMapper.writeValueAsString(Map.of(
				"email", email,
				"password", password
		));
		MvcResult result = helperMockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andReturn();
		LoginResponse response = helperJsonMapper.readValue(
				result.getResponse().getContentAsString(),
				LoginResponse.class
		);
		return response.accessToken();
	}

	protected String tokenFor(User user) {
		return helperJwtTokenService.issue(user).accessToken();
	}

	protected RequestPostProcessor bearer(String token) {
		return request -> {
			request.addHeader(HttpHeaders.AUTHORIZATION, bearerHeader(token));
			return request;
		};
	}

	protected ClaimDetailResponse submitClaim(
			String claimantToken,
			ClaimType claimType,
			String market,
			LocalDate incidentDate,
			String incidentDescription,
			String estimatedLoss
	) throws Exception {
		String body = helperJsonMapper.writeValueAsString(Map.of(
				"claimType", claimType.name(),
				"market", market,
				"incidentDate", incidentDate.toString(),
				"incidentDescription", incidentDescription,
				"estimatedLoss", estimatedLoss
		));
		MvcResult result = helperMockMvc.perform(post("/api/claims")
						.with(bearer(claimantToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn();
		return helperJsonMapper.readValue(
				result.getResponse().getContentAsString(),
				ClaimDetailResponse.class
		);
	}

	protected String bearerHeader(String token) {
		return "Bearer " + token;
	}
}
