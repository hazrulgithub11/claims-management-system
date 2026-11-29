package com.claimsplatform.assignments.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.claimsplatform.claims.domain.ClaimType;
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

class ReassignAndHistoryIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private ClaimLifecycleService lifecycleService;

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

	@Test
	void managerListsActiveOfficersWithAccurateActiveClaimCountsAndNonManagersGet403() throws Exception {
		User claimant = createUser("Claimant One", "c1@example.test", "Password123!", UserRole.CLAIMANT);
		User officerBeta = createUser("Beta Officer", "beta@example.test", "Password123!", UserRole.OFFICER);
		User officerAlpha = createUser("Alpha Officer", "alpha@example.test", "Password123!", UserRole.OFFICER);
		createInactiveUser("Inactive Officer", "inactive@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String alphaToken = tokenFor(officerAlpha);
		LocalDate date = LocalDate.now(clock).minusDays(2);

		// Alpha has 3 active (UNDER_REVIEW, INFORMATION_REQUESTED, APPROVED) + 1 SETTLED (excluded) + 1 REJECTED (excluded)
		ClaimDetailResponse underReview = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Claim under review.", "1000.00");
		ClaimDetailResponse infoReq = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Claim info requested.", "1100.00");
		ClaimDetailResponse approved = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Claim approved not settled.", "1200.00");
		ClaimDetailResponse settled = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Claim settled historical.", "1300.00");
		ClaimDetailResponse rejected = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Claim rejected historical.", "1400.00");

		for (ClaimDetailResponse c : List.of(underReview, infoReq, approved, settled, rejected)) {
			mockMvc.perform(post("/api/claims/{id}/assign", c.id()).with(bearer(alphaToken))).andExpect(status().isOk());
		}
		lifecycleService.requestInformation(infoReq.id());
		lifecycleService.approve(approved.id(), new BigDecimal("1150.00"), UserRole.OFFICER);
		lifecycleService.approve(settled.id(), new BigDecimal("1250.00"), UserRole.OFFICER);
		lifecycleService.settle(settled.id(), officerAlpha.getId());
		lifecycleService.reject(rejected.id(), UserRole.OFFICER);

		// Manager gets active officers alphabetically: Alpha (3), Beta (0); inactive officer excluded
		mockMvc.perform(get("/api/users/officers").with(bearer(tokenFor(manager))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].id").value(officerAlpha.getId()))
				.andExpect(jsonPath("$[0].name").value("Alpha Officer"))
				.andExpect(jsonPath("$[0].email").value("alpha@example.test"))
				.andExpect(jsonPath("$[0].activeClaims").value(3))
				.andExpect(jsonPath("$[1].id").value(officerBeta.getId()))
				.andExpect(jsonPath("$[1].name").value("Beta Officer"))
				.andExpect(jsonPath("$[1].email").value("beta@example.test"))
				.andExpect(jsonPath("$[1].activeClaims").value(0));

		// Officer and Claimant -> 403 FORBIDDEN
		mockMvc.perform(get("/api/users/officers").with(bearer(alphaToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		mockMvc.perform(get("/api/users/officers").with(bearer(claimantToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));
	}

	@Test
	void ac9AndAc12ManagerReassignsUnderReviewAndInfoRequestedClaimsAndHistoryShowsFullSequence() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer One", "o1@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer Two", "o2@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager Boss", "manager@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String tokenA = tokenFor(officerA);
		String tokenB = tokenFor(officerB);
		String managerToken = tokenFor(manager);
		LocalDate date = LocalDate.now(clock).minusDays(3);

		ClaimDetailResponse claim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Multi-step assignment lifecycle claim.", "4200.00");
		ClaimDetailResponse infoClaim = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Waiting for claimant documents.", "5000.00");

		// Step 1: Officer A picks up, then releases
		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(tokenA))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/release", claim.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Out of office for training."))))
				.andExpect(status().isOk());

		// While back in queue (PENDING_ASSIGNMENT), Officer B can view assignment history
		mockMvc.perform(get("/api/claims/{id}/assignments", claim.id()).with(bearer(tokenB)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].assignmentStatus").value("RELEASED"));

		// Step 2: Officer A picks up again
		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(tokenA))).andExpect(status().isOk());

		// Step 3 (AC 9): Manager reassigns UNDER_REVIEW claim to Officer B
		mockMvc.perform(post("/api/claims/{id}/reassign", claim.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"officerId", officerB.getId(),
								"reason", "  Balancing workload.  "
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
				.andExpect(jsonPath("$.currentOfficer.id").value(officerB.getId()))
				.andExpect(jsonPath("$.currentOfficer.name").value("Officer Two"));

		// Verify CLAIM_REASSIGNED audit row
		List<AuditLog> reassignAudits = auditService.findForClaim(claim.id()).stream()
				.filter(a -> AuditAction.CLAIM_REASSIGNED.name().equals(a.getAction()))
				.toList();
		assertThat(reassignAudits).hasSize(1);
		AuditLog audit = reassignAudits.getFirst();
		assertThat(audit.getActorId()).isEqualTo(manager.getId());
		assertThat(audit.getActorRole()).isEqualTo("MANAGER");
		assertThat(audit.getDetails())
				.containsEntry("fromOfficerId", officerA.getId().intValue())
				.containsEntry("toOfficerId", officerB.getId().intValue())
				.containsEntry("reason", "Balancing workload.");

		// AC 12: Manager views full assignment history newest first (ACTIVE -> REASSIGNED -> RELEASED)
		mockMvc.perform(get("/api/claims/{id}/assignments", claim.id()).with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[0].assignmentStatus").value("ACTIVE"))
				.andExpect(jsonPath("$[0].officer.id").value(officerB.getId()))
				.andExpect(jsonPath("$[0].officer.name").value("Officer Two"))
				.andExpect(jsonPath("$[0].assignedBy.id").value(manager.getId()))
				.andExpect(jsonPath("$[0].assignedBy.name").value("Manager Boss"))
				.andExpect(jsonPath("$[0].releasedAt").value(nullValue()))
				.andExpect(jsonPath("$[0].releaseReason").value(nullValue()))
				.andExpect(jsonPath("$[1].assignmentStatus").value("REASSIGNED"))
				.andExpect(jsonPath("$[1].officer.id").value(officerA.getId()))
				.andExpect(jsonPath("$[1].assignedBy.id").value(officerA.getId()))
				.andExpect(jsonPath("$[1].releasedAt").isString())
				.andExpect(jsonPath("$[1].releaseReason").value("Balancing workload."))
				.andExpect(jsonPath("$[2].assignmentStatus").value("RELEASED"))
				.andExpect(jsonPath("$[2].officer.id").value(officerA.getId()))
				.andExpect(jsonPath("$[2].releaseReason").value("Out of office for training."));

		// Officer B (current owner) can view assignment history -> 200
		mockMvc.perform(get("/api/claims/{id}/assignments", claim.id()).with(bearer(tokenB)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3));

		// Officer A (no longer assigned) gets 403 CLAIM_NOT_ASSIGNED_TO_YOU
		mockMvc.perform(get("/api/claims/{id}/assignments", claim.id()).with(bearer(tokenA)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// Claimant calling assignment history -> 403 FORBIDDEN
		mockMvc.perform(get("/api/claims/{id}/assignments", claim.id()).with(bearer(claimantToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// ASG-8: Manager also reassigns INFORMATION_REQUESTED claim keeping status unchanged
		mockMvc.perform(post("/api/claims/{id}/assign", infoClaim.id()).with(bearer(tokenA))).andExpect(status().isOk());
		lifecycleService.requestInformation(infoClaim.id());

		mockMvc.perform(post("/api/claims/{id}/reassign", infoClaim.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"officerId", officerB.getId(),
								"reason", "Specialist coverage while waiting for response."
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("INFORMATION_REQUESTED"))
				.andExpect(jsonPath("$.currentOfficer.id").value(officerB.getId()));
	}

	@Test
	void ac10Ac11InvalidTargetsStatesValidationAndRbacRejectedOnReassign() throws Exception {
		User claimant = createUser("Claimant", "c@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer A", "oa@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer B", "ob@example.test", "Password123!", UserRole.OFFICER);
		User inactiveOfficer = createInactiveUser("Inactive Officer", "inactive@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager", "m@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String tokenA = tokenFor(officerA);
		String managerToken = tokenFor(manager);
		LocalDate date = LocalDate.now(clock).minusDays(1);

		ClaimDetailResponse activeClaim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Active claim for validation checks.", "2000.00");
		ClaimDetailResponse pendingClaim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Pending unassigned claim.", "1500.00");
		ClaimDetailResponse settledClaim = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Settled terminal claim.", "3000.00");

		mockMvc.perform(post("/api/claims/{id}/assign", activeClaim.id()).with(bearer(tokenA))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/assign", settledClaim.id()).with(bearer(tokenA))).andExpect(status().isOk());
		lifecycleService.approve(settledClaim.id(), new BigDecimal("2900.00"), UserRole.OFFICER);
		lifecycleService.settle(settledClaim.id(), officerA.getId());

		// AC 10: invalid targets -> 400 INVALID_REASSIGNMENT_TARGET
		for (Long invalidTargetId : List.of(
				officerA.getId(),          // same officer
				inactiveOfficer.getId(),   // inactive officer
				claimant.getId(),          // non-officer (claimant)
				manager.getId(),           // non-officer (manager)
				999999L                    // non-existent user
		)) {
			mockMvc.perform(post("/api/claims/{id}/reassign", activeClaim.id())
							.with(bearer(managerToken))
							.contentType(MediaType.APPLICATION_JSON)
							.content(jsonMapper.writeValueAsString(Map.of(
									"officerId", invalidTargetId,
									"reason", "Attempting invalid reassignment."
							))))
					.andExpect(status().isBadRequest())
					.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
					.andExpect(jsonPath("$.code").value("INVALID_REASSIGNMENT_TARGET"));
		}

		// Blank reason -> 400 VALIDATION_FAILED
		mockMvc.perform(post("/api/claims/{id}/reassign", activeClaim.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"officerId", officerB.getId(),
								"reason", "  "
						))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("reason")));

		// Invalid claim states (PENDING_ASSIGNMENT, SETTLED) -> 409 INVALID_STATE_TRANSITION
		String validReassign = jsonMapper.writeValueAsString(Map.of(
				"officerId", officerB.getId(),
				"reason", "Balancing team workload."
		));
		for (Long invalidStateClaimId : List.of(pendingClaim.id(), settledClaim.id())) {
			mockMvc.perform(post("/api/claims/{id}/reassign", invalidStateClaimId)
							.with(bearer(managerToken))
							.contentType(MediaType.APPLICATION_JSON)
							.content(validReassign))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
		}

		// AC 11: Officer and Claimant calling reassign -> 403 FORBIDDEN
		for (String forbiddenToken : List.of(tokenA, claimantToken)) {
			mockMvc.perform(post("/api/claims/{id}/reassign", activeClaim.id())
							.with(bearer(forbiddenToken))
							.contentType(MediaType.APPLICATION_JSON)
							.content(validReassign))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}

		// Missing claim -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(post("/api/claims/{id}/reassign", 999999L)
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(validReassign))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));
	}
}
