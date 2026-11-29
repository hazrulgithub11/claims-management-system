package com.claimsplatform.claims.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.claims.infrastructure.ClaimRepository;
import com.claimsplatform.shared.error.InvalidStateTransitionException;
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

class WithdrawClaimIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private ClaimLifecycleService lifecycleService;

	@Autowired
	private ClaimRepository claimRepository;

	@Autowired
	private AuditService auditService;

	@Autowired
	private Clock clock;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void cleanUp() {
		jdbcTemplate.execute("TRUNCATE TABLE audit_log, claim_assignments, claims, users RESTART IDENTITY CASCADE");
	}

	/**
	 * Mandatory Test #8 (code-standards.md §8.2, claim-withdrawal.md AC 1):
	 * Claimant withdraws own PENDING_ASSIGNMENT claim with a reason; claim kept as WITHDRAWN with audit row.
	 */
	@Test
	void claimantWithdrawsPendingClaim() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		String token = tokenFor(claimant);
		ClaimDetailResponse claim = submitClaim(
				token,
				ClaimType.MOTOR,
				"XA",
				LocalDate.now(clock).minusDays(2),
				"Minor bumper scratch in car park.",
				"850.00"
		);

		String body = jsonMapper.writeValueAsString(Map.of(
				"reason", "  Repaired privately; no longer claiming.  "
		));

		mockMvc.perform(post("/api/claims/{id}/withdraw", claim.id())
						.with(bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(claim.id()))
				.andExpect(jsonPath("$.status").value("WITHDRAWN"))
				.andExpect(jsonPath("$.withdrawalReason").value("Repaired privately; no longer claiming."))
				.andExpect(jsonPath("$.withdrawnAt").isString())
				.andExpect(jsonPath("$.allowedActions", empty()));

		Claim persisted = claimRepository.findById(claim.id()).orElseThrow();
		assertThat(persisted.getStatus()).isEqualTo(ClaimStatus.WITHDRAWN);
		assertThat(persisted.getWithdrawalReason()).isEqualTo("Repaired privately; no longer claiming.");
		assertThat(persisted.getWithdrawnAt()).isNotNull();

		List<AuditLog> audits = auditService.findForClaim(claim.id());
		assertThat(audits).hasSize(2);
		AuditLog withdrawAudit = audits.get(1);
		assertThat(withdrawAudit.getAction()).isEqualTo(AuditAction.CLAIM_WITHDRAWN.name());
		assertThat(withdrawAudit.getActorId()).isEqualTo(claimant.getId());
		assertThat(withdrawAudit.getActorRole()).isEqualTo("CLAIMANT");
		assertThat(withdrawAudit.getDetails())
				.containsEntry("fromStatus", "PENDING_ASSIGNMENT")
				.containsEntry("toStatus", "WITHDRAWN")
				.containsEntry("reason", "Repaired privately; no longer claiming.");
	}

	/**
	 * Mandatory Test #9 (code-standards.md §8.2, claim-withdrawal.md AC 2):
	 * Claimant cannot withdraw a claim once it has been picked up (or in any non-PENDING_ASSIGNMENT status).
	 */
	@Test
	void claimantCannotWithdrawAssignedClaim() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);
		String token = tokenFor(claimant);

		ClaimDetailResponse claim = submitClaim(
				token,
				ClaimType.MOTOR,
				"XA",
				LocalDate.now(clock).minusDays(2),
				"Side panel dent on driver side door.",
				"1500.00"
		);
		lifecycleService.pickUpAtomically(claim.id(), officer.getId());

		String body = jsonMapper.writeValueAsString(Map.of(
				"reason", "Changed my mind after review started."
		));

		mockMvc.perform(post("/api/claims/{id}/withdraw", claim.id())
						.with(bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

		Claim unchanged = claimRepository.findById(claim.id()).orElseThrow();
		assertThat(unchanged.getStatus()).isEqualTo(ClaimStatus.UNDER_REVIEW);
		assertThat(unchanged.getWithdrawalReason()).isNull();
		assertThat(unchanged.getWithdrawnAt()).isNull();
		assertThat(auditService.findForClaim(claim.id())).hasSize(1);
	}

	@Test
	void ac3Ac4Ac5AuthorizationAndValidationEnforcedOnWithdraw() throws Exception {
		User owner = createUser("Owner Claimant", "owner@example.test", "Password123!", UserRole.CLAIMANT);
		User other = createUser("Other Claimant", "other@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager1@example.test", "Password123!", UserRole.MANAGER);

		String ownerToken = tokenFor(owner);
		ClaimDetailResponse claim = submitClaim(
				ownerToken,
				ClaimType.PROPERTY,
				"XB",
				LocalDate.now(clock).minusDays(1),
				"Kitchen pipe burst causing cabinet water damage.",
				"2200.00"
		);

		String validBody = jsonMapper.writeValueAsString(Map.of("reason", "No longer needed to proceed."));

		// AC 3: another claimant -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(post("/api/claims/{id}/withdraw", claim.id())
						.with(bearer(tokenFor(other)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(validBody))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));

		// AC 4: officer and manager -> 403 FORBIDDEN
		for (User staff : List.of(officer, manager)) {
			mockMvc.perform(post("/api/claims/{id}/withdraw", claim.id())
							.with(bearer(tokenFor(staff)))
							.contentType(MediaType.APPLICATION_JSON)
							.content(validBody))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}

		// AC 5: blank or too-short reason -> 400 VALIDATION_FAILED
		for (String badReason : List.of("   ", "abc")) {
			String badBody = jsonMapper.writeValueAsString(Map.of("reason", badReason));
			mockMvc.perform(post("/api/claims/{id}/withdraw", claim.id())
							.with(bearer(ownerToken))
							.contentType(MediaType.APPLICATION_JSON)
							.content(badBody))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
					.andExpect(jsonPath("$.errors[*].field", hasItem("reason")));
		}

		assertThat(claimRepository.findById(claim.id()).orElseThrow().getStatus())
				.isEqualTo(ClaimStatus.PENDING_ASSIGNMENT);
	}

	@Test
	void ac6AndAc7ReleasedClaimCanBeWithdrawnAndWithdrawnClaimCannotBePickedUp() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);
		String token = tokenFor(claimant);

		ClaimDetailResponse claim = submitClaim(
				token,
				ClaimType.MOTOR,
				"XA",
				LocalDate.now(clock).minusDays(4),
				"Rear window shattered in hailstorm.",
				"1100.00"
		);

		lifecycleService.pickUpAtomically(claim.id(), officer.getId());
		lifecycleService.release(claim.id());

		String body = jsonMapper.writeValueAsString(Map.of("reason", "Replaced glass out of pocket."));
		mockMvc.perform(post("/api/claims/{id}/withdraw", claim.id())
						.with(bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("WITHDRAWN"));

		assertThatThrownBy(() -> lifecycleService.pickUpAtomically(claim.id(), officer.getId()))
				.isInstanceOf(InvalidStateTransitionException.class);
	}
}
