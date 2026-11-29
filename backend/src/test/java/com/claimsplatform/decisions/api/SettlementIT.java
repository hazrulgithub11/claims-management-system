package com.claimsplatform.decisions.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.assignments.domain.AssignmentStatus;
import com.claimsplatform.assignments.domain.ClaimAssignment;
import com.claimsplatform.assignments.infrastructure.ClaimAssignmentRepository;
import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.claims.infrastructure.ClaimRepository;
import com.claimsplatform.decisions.domain.ClaimDecision;
import com.claimsplatform.decisions.domain.DecisionType;
import com.claimsplatform.decisions.infrastructure.ClaimDecisionRepository;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;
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

class SettlementIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private ClaimRepository claimRepository;

	@Autowired
	private ClaimDecisionRepository decisionRepository;

	@Autowired
	private ClaimAssignmentRepository assignmentRepository;

	@Autowired
	private AuditService auditService;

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

	/**
	 * Mandatory Test #12 (code-standards.md §8.2, claim-assessment.md AC 10, OQ-02):
	 * Approved settlement amount is persisted identically on claims and claim_decisions,
	 * preserved unchanged on settlement, settledAt/settledBy populated, active assignment marked COMPLETED,
	 * and CLAIM_SETTLED audit row recorded.
	 */
	@Test
	void settlementAmountRecordedCorrectly() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String officerToken = tokenFor(officer);
		String managerToken = tokenFor(manager);
		LocalDate date = LocalDate.now(clock).minusDays(4);

		// Flow 1: Officer-approved claim settled with optional payment reference note
		ClaimDetailResponse claim1 = submitClaim(
				claimantToken,
				ClaimType.MOTOR,
				"XA",
				date,
				"Rear bumper damage at junction.",
				"1500.00"
		);

		mockMvc.perform(post("/api/claims/{id}/assign", claim1.id()).with(bearer(officerToken)))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/claims/{id}/approve", claim1.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"settlementAmount", "1250.50",
								"note", "Verified invoice total."
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"))
				.andExpect(jsonPath("$.settlementAmount").value("1250.50"));

		mockMvc.perform(post("/api/claims/{id}/settle", claim1.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"note", "Payment reference ABC-123"
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(claim1.id()))
				.andExpect(jsonPath("$.status").value("SETTLED"))
				.andExpect(jsonPath("$.settlementAmount").value("1250.50"))
				.andExpect(jsonPath("$.settledAt").isNotEmpty())
				.andExpect(jsonPath("$.decision.decision").value("APPROVED"))
				.andExpect(jsonPath("$.decision.settlementAmount").value("1250.50"))
				.andExpect(jsonPath("$.allowedActions").isEmpty());

		Claim settled = claimRepository.findById(claim1.id()).orElseThrow();
		assertThat(settled.getStatus()).isEqualTo(ClaimStatus.SETTLED);
		assertThat(settled.getSettlementAmount()).isEqualByComparingTo(new BigDecimal("1250.50"));
		assertThat(settled.getSettledBy()).isEqualTo(officer.getId());
		assertThat(settled.getSettledAt()).isNotNull();

		ClaimDecision decision = decisionRepository.findTopByClaimIdOrderByDecidedAtDescIdDesc(claim1.id()).orElseThrow();
		assertThat(decision.getDecision()).isEqualTo(DecisionType.APPROVED);
		assertThat(decision.getSettlementAmount()).isEqualByComparingTo(new BigDecimal("1250.50"));
		assertThat(settled.getSettlementAmount()).isEqualByComparingTo(decision.getSettlementAmount());

		List<ClaimAssignment> assignments = assignmentRepository.findByClaimIdOrderByAssignedAtDescIdDesc(claim1.id());
		assertThat(assignments).hasSize(1);
		assertThat(assignments.getFirst().getAssignmentStatus()).isEqualTo(AssignmentStatus.COMPLETED);
		assertThat(assignments.getFirst().getReleasedAt()).isNotNull();

		AuditLog settleAudit = auditService.findForClaim(claim1.id()).stream()
				.filter(a -> AuditAction.CLAIM_SETTLED.name().equals(a.getAction()))
				.findFirst()
				.orElseThrow();
		assertThat(settleAudit.getActorId()).isEqualTo(officer.getId());
		assertThat(settleAudit.getActorRole()).isEqualTo("OFFICER");
		assertThat(settleAudit.getDetails())
				.containsEntry("fromStatus", "APPROVED")
				.containsEntry("toStatus", "SETTLED")
				.containsEntry("settlementAmount", "1250.50")
				.containsEntry("currency", "USD")
				.containsEntry("note", "Payment reference ABC-123");

		// Flow 2: Manager-approved claim settled by assigned officer with NO request body at all
		ClaimDetailResponse claim2 = submitClaim(
				claimantToken,
				ClaimType.PROPERTY,
				"XB",
				date,
				"Broken skylight during hailstorm.",
				"2600.00"
		);
		mockMvc.perform(post("/api/claims/{id}/assign", claim2.id()).with(bearer(officerToken)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", claim2.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "2499.95"))))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/claims/{id}/settle", claim2.id()).with(bearer(officerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("SETTLED"))
				.andExpect(jsonPath("$.settlementAmount").value("2499.95"))
				.andExpect(jsonPath("$.allowedActions").isEmpty());

		Claim settled2 = claimRepository.findById(claim2.id()).orElseThrow();
		assertThat(settled2.getSettlementAmount()).isEqualByComparingTo(new BigDecimal("2499.95"));
		assertThat(settled2.getSettledBy()).isEqualTo(officer.getId());
	}

	@Test
	void settleEnforcesRbacOwnershipStateAndValidationGuards() throws Exception {
		User claimant = createUser("Claimant", "c@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer A", "oa@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer B", "ob@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager", "m@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String tokenA = tokenFor(officerA);
		String tokenB = tokenFor(officerB);
		String managerToken = tokenFor(manager);
		LocalDate date = LocalDate.now(clock).minusDays(2);

		ClaimDetailResponse approvedClaim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Approved claim ready to settle.", "1500.00");
		ClaimDetailResponse underReviewClaim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Still under review.", "1500.00");
		ClaimDetailResponse pendingClaim = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Pending in queue.", "1500.00");

		mockMvc.perform(post("/api/claims/{id}/assign", approvedClaim.id()).with(bearer(tokenA))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", approvedClaim.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "1400.00"))))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/assign", underReviewClaim.id()).with(bearer(tokenA))).andExpect(status().isOk());

		// AC 11: Manager and Claimant cannot settle -> 403 FORBIDDEN
		for (String forbiddenToken : List.of(managerToken, claimantToken)) {
			mockMvc.perform(post("/api/claims/{id}/settle", approvedClaim.id()).with(bearer(forbiddenToken)))
					.andExpect(status().isForbidden())
					.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}

		// AC 2: Another officer cannot settle Officer A's approved claim -> 403 CLAIM_NOT_ASSIGNED_TO_YOU
		mockMvc.perform(post("/api/claims/{id}/settle", approvedClaim.id()).with(bearer(tokenB)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// Settling non-APPROVED claims (UNDER_REVIEW, PENDING_ASSIGNMENT) -> 409 INVALID_STATE_TRANSITION
		for (Long id : List.of(underReviewClaim.id(), pendingClaim.id())) {
			mockMvc.perform(post("/api/claims/{id}/settle", id).with(bearer(tokenA)))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
		}

		// Overlong note -> 400 VALIDATION_FAILED
		mockMvc.perform(post("/api/claims/{id}/settle", approvedClaim.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("note", "x".repeat(1001)))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("note")));

		// Settle succeeds once, double-settle -> 409 INVALID_STATE_TRANSITION
		mockMvc.perform(post("/api/claims/{id}/settle", approvedClaim.id()).with(bearer(tokenA)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("SETTLED"));

		mockMvc.perform(post("/api/claims/{id}/settle", approvedClaim.id()).with(bearer(tokenA)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

		// Non-existent claim -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(post("/api/claims/{id}/settle", 999999L).with(bearer(tokenA)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));
	}
}
