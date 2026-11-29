package com.claimsplatform.decisions.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.decisions.infrastructure.ClaimDecisionRepository;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/**
 * Mandatory Test #10 — API level (code-standards.md §8.2, claim-assessment.md AC 9 & AC 12):
 * Verifies HTTP endpoints return 409 INVALID_STATE_TRANSITION for disallowed lifecycle transitions.
 */
class InvalidTransitionIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private ClaimDecisionRepository decisionRepository;

	@Autowired
	private Clock clock;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void cleanUp() {
		jdbcTemplate.execute(
				"TRUNCATE TABLE audit_log, claim_decisions, claim_information_requests, claim_assignments, claims, users RESTART IDENTITY CASCADE"
		);
	}

	@Test
	void rejectsInvalidDecisionAndLifecycleTransitionsWith409() throws Exception {
		User claimant = createUser("Claimant", "c@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer", "o@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager", "m@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String officerToken = tokenFor(officer);
		String managerToken = tokenFor(manager);
		LocalDate date = LocalDate.now(clock).minusDays(2);

		String approveBody = jsonMapper.writeValueAsString(Map.of("settlementAmount", "1000.00"));
		String rejectBody = jsonMapper.writeValueAsString(Map.of("reason", "Invalid state test reason."));

		// 1. PENDING_ASSIGNMENT: neither officer nor manager can approve or reject
		ClaimDetailResponse pending = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Pending claim.", "1200.00");
		for (String token : List.of(officerToken, managerToken)) {
			assertInvalidTransition(pending.id(), "/approve", token, approveBody);
			assertInvalidTransition(pending.id(), "/reject", token, rejectBody);
		}
		assertThat(decisionRepository.findByClaimIdOrderByDecidedAtAscIdAsc(pending.id())).isEmpty();

		// 2. INFORMATION_REQUESTED: assigned officer CANNOT approve or reject (AC 9, OQ-01)
		ClaimDetailResponse infoRequested = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Info requested claim.", "1200.00");
		mockMvc.perform(post("/api/claims/{id}/assign", infoRequested.id()).with(bearer(officerToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/request-information", infoRequested.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "Please upload invoice."))))
				.andExpect(status().isOk());

		assertInvalidTransition(infoRequested.id(), "/approve", officerToken, approveBody);
		assertInvalidTransition(infoRequested.id(), "/reject", officerToken, rejectBody);
		assertThat(decisionRepository.findByClaimIdOrderByDecidedAtAscIdAsc(infoRequested.id())).isEmpty();

		// 3. WITHDRAWN (terminal): cannot approve or reject
		ClaimDetailResponse withdrawn = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Withdrawn claim.", "1200.00");
		mockMvc.perform(post("/api/claims/{id}/withdraw", withdrawn.id())
						.with(bearer(claimantToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Resolved privately."))))
				.andExpect(status().isOk());
		for (String token : List.of(officerToken, managerToken)) {
			assertInvalidTransition(withdrawn.id(), "/approve", token, approveBody);
			assertInvalidTransition(withdrawn.id(), "/reject", token, rejectBody);
		}

		// 4. APPROVED: cannot approve again or reject
		ClaimDetailResponse approved = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Already approved claim.", "1200.00");
		mockMvc.perform(post("/api/claims/{id}/assign", approved.id()).with(bearer(officerToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", approved.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(approveBody))
				.andExpect(status().isOk());
		for (String token : List.of(officerToken, managerToken)) {
			assertInvalidTransition(approved.id(), "/approve", token, approveBody);
			assertInvalidTransition(approved.id(), "/reject", token, rejectBody);
		}

		// 5. REJECTED (terminal): cannot approve or reject again
		ClaimDetailResponse rejected = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Already rejected claim.", "1200.00");
		mockMvc.perform(post("/api/claims/{id}/assign", rejected.id()).with(bearer(officerToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/reject", rejected.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(rejectBody))
				.andExpect(status().isOk());
		for (String token : List.of(officerToken, managerToken)) {
			assertInvalidTransition(rejected.id(), "/approve", token, approveBody);
			assertInvalidTransition(rejected.id(), "/reject", token, rejectBody);
		}

		// 6. SETTLED (terminal): cannot approve, reject, or settle again; UNDER_REVIEW cannot be settled directly
		ClaimDetailResponse settled = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Settled claim.", "1200.00");
		mockMvc.perform(post("/api/claims/{id}/assign", settled.id()).with(bearer(officerToken))).andExpect(status().isOk());
		assertInvalidTransition(settled.id(), "/settle", officerToken, "{}");
		mockMvc.perform(post("/api/claims/{id}/approve", settled.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(approveBody))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/settle", settled.id()).with(bearer(officerToken)))
				.andExpect(status().isOk());
		assertInvalidTransition(settled.id(), "/settle", officerToken, "{}");
		for (String token : List.of(officerToken, managerToken)) {
			assertInvalidTransition(settled.id(), "/approve", token, approveBody);
			assertInvalidTransition(settled.id(), "/reject", token, rejectBody);
		}
	}

	private void assertInvalidTransition(Long claimId, String actionSuffix, String token, String body) throws Exception {
		mockMvc.perform(post("/api/claims/{id}" + actionSuffix, claimId)
						.with(bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
	}
}
