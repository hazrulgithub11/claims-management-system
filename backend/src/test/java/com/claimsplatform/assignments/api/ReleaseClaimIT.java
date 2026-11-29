package com.claimsplatform.assignments.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.claims.infrastructure.ClaimRepository;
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

class ReleaseClaimIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private ClaimRepository claimRepository;

	@Autowired
	private ClaimAssignmentRepository assignmentRepository;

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

	/**
	 * Mandatory Test #6 (code-standards.md §8.2, claim-assignment.md AC 5):
	 * Officer releases own UNDER_REVIEW claim with reason; assignment marked RELEASED with timestamp + reason
	 * and CLAIM_RELEASED audit row recorded.
	 */
	@Test
	void officerReleasesOwnClaimWithReason() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer Alpha", "officera@example.test", "Password123!", UserRole.OFFICER);

		ClaimDetailResponse claim = submitClaim(
				tokenFor(claimant),
				ClaimType.MOTOR,
				"XA",
				LocalDate.now(clock).minusDays(2),
				"Front bumper collision at parking ramp.",
				"2400.00"
		);

		String officerToken = tokenFor(officer);
		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(officerToken)))
				.andExpect(status().isOk());

		String releaseBody = jsonMapper.writeValueAsString(Map.of(
				"reason", "  Conflict of interest: I know the claimant.  "
		));

		mockMvc.perform(post("/api/claims/{id}/release", claim.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(releaseBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(claim.id()))
				.andExpect(jsonPath("$.status").value("PENDING_ASSIGNMENT"))
				.andExpect(jsonPath("$.currentOfficer").value(nullValue()))
				.andExpect(jsonPath("$.allowedActions", contains("ASSIGN")));

		List<ClaimAssignment> assignments = assignmentRepository.findByClaimIdOrderByAssignedAtDescIdDesc(claim.id());
		assertThat(assignments).hasSize(1);
		ClaimAssignment released = assignments.getFirst();
		assertThat(released.getAssignmentStatus()).isEqualTo(AssignmentStatus.RELEASED);
		assertThat(released.getReleasedAt()).isNotNull();
		assertThat(released.getReleaseReason()).isEqualTo("Conflict of interest: I know the claimant.");

		List<AuditLog> releaseAudits = auditService.findForClaim(claim.id()).stream()
				.filter(a -> AuditAction.CLAIM_RELEASED.name().equals(a.getAction()))
				.toList();
		assertThat(releaseAudits).hasSize(1);
		AuditLog audit = releaseAudits.getFirst();
		assertThat(audit.getActorId()).isEqualTo(officer.getId());
		assertThat(audit.getActorRole()).isEqualTo("OFFICER");
		assertThat(audit.getDetails())
				.containsEntry("fromStatus", "UNDER_REVIEW")
				.containsEntry("toStatus", "PENDING_ASSIGNMENT")
				.containsEntry("officerId", officer.getId().intValue())
				.containsEntry("reason", "Conflict of interest: I know the claimant.");
	}

	/**
	 * Mandatory Test #7 (code-standards.md §8.2, claim-assignment.md AC 5 & AC 8):
	 * Released claim returns to PENDING_ASSIGNMENT, reappears in shared queue,
	 * and another officer can pick it up creating a new ACTIVE row while preserving the RELEASED row.
	 */
	@Test
	void releasedClaimReturnsToPendingAssignment() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer Alpha", "officera@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer Beta", "officerb@example.test", "Password123!", UserRole.OFFICER);

		ClaimDetailResponse claim = submitClaim(
				tokenFor(claimant),
				ClaimType.PROPERTY,
				"XB",
				LocalDate.now(clock).minusDays(3),
				"Broken sliding glass door after storm.",
				"3100.00"
		);

		String tokenA = tokenFor(officerA);
		String tokenB = tokenFor(officerB);

		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(tokenA)))
				.andExpect(status().isOk());

		String releaseBody = jsonMapper.writeValueAsString(Map.of("reason", "Reassigning back to team queue due to leave."));
		mockMvc.perform(post("/api/claims/{id}/release", claim.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(releaseBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PENDING_ASSIGNMENT"));

		Claim persisted = claimRepository.findById(claim.id()).orElseThrow();
		assertThat(persisted.getStatus()).isEqualTo(ClaimStatus.PENDING_ASSIGNMENT);
		assertThat(persisted.getCurrentOfficerId()).isNull();

		// Claim reappears in shared queue
		mockMvc.perform(get("/api/assignments/queue").with(bearer(tokenB)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].id").value(claim.id()));

		// AC 8: Officer B picks it up -> new ACTIVE row created while RELEASED row is preserved
		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(tokenB)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
				.andExpect(jsonPath("$.currentOfficer.id").value(officerB.getId()));

		List<ClaimAssignment> history = assignmentRepository.findByClaimIdOrderByAssignedAtDescIdDesc(claim.id());
		assertThat(history).hasSize(2);
		assertThat(history.get(0).getAssignmentStatus()).isEqualTo(AssignmentStatus.ACTIVE);
		assertThat(history.get(0).getOfficerId()).isEqualTo(officerB.getId());
		assertThat(history.get(1).getAssignmentStatus()).isEqualTo(AssignmentStatus.RELEASED);
		assertThat(history.get(1).getOfficerId()).isEqualTo(officerA.getId());
		assertThat(history.get(1).getReleaseReason()).isEqualTo("Reassigning back to team queue due to leave.");
	}

	@Test
	void ac6Ac7Oq03AndRbacEnforcedOnReleaseEndpoint() throws Exception {
		User claimant = createUser("Claimant", "c@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer A", "oa@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer B", "ob@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager", "m@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String tokenA = tokenFor(officerA);
		String tokenB = tokenFor(officerB);
		LocalDate date = LocalDate.now(clock).minusDays(1);

		ClaimDetailResponse activeClaim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Active claim for release checks.", "1200.00");
		ClaimDetailResponse infoRequestedClaim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Claim waiting for claimant info.", "1800.00");
		ClaimDetailResponse pendingClaim = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Unassigned pending claim.", "900.00");

		mockMvc.perform(post("/api/claims/{id}/assign", activeClaim.id()).with(bearer(tokenA))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/assign", infoRequestedClaim.id()).with(bearer(tokenA))).andExpect(status().isOk());
		lifecycleService.requestInformation(infoRequestedClaim.id());

		String validReason = jsonMapper.writeValueAsString(Map.of("reason", "Valid release reason for test."));

		// AC 6: Officer B cannot release Officer A's claim -> 403 CLAIM_NOT_ASSIGNED_TO_YOU
		mockMvc.perform(post("/api/claims/{id}/release", activeClaim.id())
						.with(bearer(tokenB))
						.contentType(MediaType.APPLICATION_JSON)
						.content(validReason))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// AC 7: Blank reason -> 400 VALIDATION_FAILED
		mockMvc.perform(post("/api/claims/{id}/release", activeClaim.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "   "))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("reason")));

		// OQ-03: Officer A cannot release INFORMATION_REQUESTED claim -> 409 INVALID_STATE_TRANSITION
		mockMvc.perform(post("/api/claims/{id}/release", infoRequestedClaim.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(validReason))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

		// Releasing PENDING_ASSIGNMENT claim -> 409 INVALID_STATE_TRANSITION
		mockMvc.perform(post("/api/claims/{id}/release", pendingClaim.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(validReason))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

		// Manager and Claimant calling release -> 403 FORBIDDEN
		for (User forbidden : List.of(manager, claimant)) {
			mockMvc.perform(post("/api/claims/{id}/release", activeClaim.id())
							.with(bearer(tokenFor(forbidden)))
							.contentType(MediaType.APPLICATION_JSON)
							.content(validReason))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}

		// Non-existent claim -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(post("/api/claims/{id}/release", 999999L)
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(validReason))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));
	}
}
