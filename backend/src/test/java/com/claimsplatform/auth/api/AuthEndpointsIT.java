package com.claimsplatform.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.auth.api.dto.UserResponse;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import com.claimsplatform.users.infrastructure.UserRepository;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class AuthEndpointsIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private AuditService auditService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void cleanUp() {
		jdbcTemplate.execute("TRUNCATE TABLE audit_log, users RESTART IDENTITY CASCADE");
	}

	@Test
	void ac1RegisterCreatesClaimantWritesAuditAndOmitsPassword() throws Exception {
		String body = jsonMapper.writeValueAsString(Map.of(
				"name", "  Aisha Rahman  ",
				"email", "  Aisha.Rahman@Example.Test ",
				"password", "SecurePass123!"
		));

		MvcResult result = mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(header().string(HttpHeaders.LOCATION, "/api/auth/me"))
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.name").value("Aisha Rahman"))
				.andExpect(jsonPath("$.email").value("aisha.rahman@example.test"))
				.andExpect(jsonPath("$.role").value("CLAIMANT"))
				.andExpect(jsonPath("$.password").doesNotExist())
				.andExpect(jsonPath("$.passwordHash").doesNotExist())
				.andReturn();

		String responseJson = result.getResponse().getContentAsString();
		assertThat(responseJson).doesNotContain("SecurePass123!");

		UserResponse created = jsonMapper.readValue(responseJson, UserResponse.class);
		List<AuditLog> audits = auditService.findForEntity(AuditEntityType.USER, created.id());
		assertThat(audits).hasSize(1);
		assertThat(audits.getFirst().getAction()).isEqualTo(AuditAction.USER_REGISTERED.name());
		assertThat(audits.getFirst().getActorId()).isEqualTo(created.id());
		assertThat(audits.getFirst().getActorRole()).isEqualTo("CLAIMANT");
		assertThat(audits.getFirst().getDetails()).containsEntry("email", "aisha.rahman@example.test");
	}

	@Test
	void ac2DuplicateEmailCaseInsensitiveReturns409EmailAlreadyRegistered() throws Exception {
		registerClaimant("Aisha Rahman", "aisha@example.test", "SecurePass123!");

		String duplicateBody = jsonMapper.writeValueAsString(Map.of(
				"name", "Aisha Duplicate",
				"email", "  AISHA@EXAMPLE.TEST  ",
				"password", "AnotherPass123!"
		));

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(duplicateBody))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"))
				.andExpect(jsonPath("$.status").value(409));

		assertThat(userRepository.count()).isEqualTo(1);
	}

	@Test
	void ac3ExtraRoleFieldInRegisterPayloadIsIgnoredAndAlwaysCreatesClaimant() throws Exception {
		String body = """
				{
				  "name": "Sneaky User",
				  "email": "sneaky@example.test",
				  "password": "ValidPassword1!",
				  "role": "MANAGER",
				  "active": false
				}
				""";

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.role").value("CLAIMANT"));

		User persisted = userRepository.findByEmail("sneaky@example.test").orElseThrow();
		assertThat(persisted.getRole()).isEqualTo(UserRole.CLAIMANT);
		assertThat(persisted.isActive()).isTrue();
	}

	@Test
	void registerRejectsPasswordOver72BytesAndInvalidFieldsWith400ValidationFailed() throws Exception {
		String multiByteOver72 = "é".repeat(37); // 37 chars, 74 UTF-8 bytes
		String over72Body = jsonMapper.writeValueAsString(Map.of(
				"name", "Aisha",
				"email", "aisha@example.test",
				"password", multiByteOver72
		));

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(over72Body))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("password")));

		String shortPasswordBody = jsonMapper.writeValueAsString(Map.of(
				"name", "",
				"email", "not-an-email",
				"password", "short"
		));

		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(shortPasswordBody))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("name")))
				.andExpect(jsonPath("$.errors[*].field", hasItem("email")))
				.andExpect(jsonPath("$.errors[*].field", hasItem("password")));
	}

	@Test
	void ac4LoginHappyPathReturnsBearerJwtAndUserProfileForClaimantAndStaff() throws Exception {
		UserResponse claimant = registerClaimant("Aisha Rahman", "aisha@example.test", "SecurePass123!");
		User officer = createUser("Officer One", "officer1@example.test", "OfficerPass123!", UserRole.OFFICER);

		String claimantLoginBody = jsonMapper.writeValueAsString(Map.of(
				"email", "  AISHA@Example.Test ",
				"password", "SecurePass123!"
		));

		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(claimantLoginBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isString())
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresAt").isString())
				.andExpect(jsonPath("$.user.id").value(claimant.id()))
				.andExpect(jsonPath("$.user.name").value("Aisha Rahman"))
				.andExpect(jsonPath("$.user.email").value("aisha@example.test"))
				.andExpect(jsonPath("$.user.role").value("CLAIMANT"));

		String officerToken = loginAndGetToken("officer1@example.test", "OfficerPass123!");
		mockMvc.perform(get("/api/auth/me").with(bearer(officerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(officer.getId()))
				.andExpect(jsonPath("$.role").value("OFFICER"));
	}

	@Test
	void ac5WrongPasswordUnknownEmailAndInactiveUserReturnIdentical401InvalidCredentials() throws Exception {
		registerClaimant("Active User", "active@example.test", "CorrectPass123!");
		createInactiveUser("Inactive User", "inactive@example.test", "InactivePass123!", UserRole.OFFICER);

		String wrongPasswordDetail = assertLoginReturns401InvalidCredentials("active@example.test", "WrongPass123!");
		String unknownEmailDetail = assertLoginReturns401InvalidCredentials("nobody@example.test", "WhateverPass123!");
		String inactiveUserDetail = assertLoginReturns401InvalidCredentials("inactive@example.test", "InactivePass123!");

		assertThat(wrongPasswordDetail)
				.isEqualTo("Invalid email or password")
				.isEqualTo(unknownEmailDetail)
				.isEqualTo(inactiveUserDetail);
	}

	@Test
	void ac6Ac7Ac8MeAndRoleProtectedEndpointsEnforceAuthenticationAndRbac() throws Exception {
		UserResponse claimant = registerClaimant("Aisha Rahman", "aisha@example.test", "SecurePass123!");
		String claimantToken = loginAndGetToken("aisha@example.test", "SecurePass123!");

		// AC 6: valid token on /api/auth/me -> 200
		mockMvc.perform(get("/api/auth/me").with(bearer(claimantToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(claimant.id()))
				.andExpect(jsonPath("$.name").value("Aisha Rahman"))
				.andExpect(jsonPath("$.email").value("aisha@example.test"))
				.andExpect(jsonPath("$.role").value("CLAIMANT"));

		// AC 7: missing token on /api/auth/me -> 401 UNAUTHENTICATED
		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

		// AC 8: claimant calling /api/management/dashboard -> 403 FORBIDDEN
		mockMvc.perform(get("/api/management/dashboard").with(bearer(claimantToken)))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));
	}

	private String assertLoginReturns401InvalidCredentials(String email, String password) throws Exception {
		String body = jsonMapper.writeValueAsString(Map.of("email", email, "password", password));
		MvcResult result = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
				.andReturn();

		JsonNode node = jsonMapper.readTree(result.getResponse().getContentAsString());
		return node.path("detail").asString();
	}
}
