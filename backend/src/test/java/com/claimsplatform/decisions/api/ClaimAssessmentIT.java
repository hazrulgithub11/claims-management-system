package com.claimsplatform.decisions.api;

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
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.claims.infrastructure.ClaimRepository;
import com.claimsplatform.decisions.domain.ClaimDecision;
import com.claimsplatform.decisions.domain.DecisionMakerRole;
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

class ClaimAssessmentIT extends AbstractIntegrationTest {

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
	 * Mandatory Test #2 (code-standards.md §8.2, claim-assessment.md AC 2):
	 * An officer who is not assigned to a claim receives 403 CLAIM_NOT_ASSIGNED_TO_YOU on
	 * request-information, approve, and reject, with no state change or decision/audit rows created.
	 */
	@Test
	void officerCannotProcessAnotherOfficersClaim() throws Exception {
		User claimant = createUser("Claimant A", "ca@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer Alpha", "oa@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer Beta", "ob@example.test", "Password123!", UserRole.OFFICER);

		ClaimDetailResponse claim = submitClaim(
				tokenFor(claimant),
				ClaimType.MOTOR,
				"XA",
				LocalDate.now(clock).minusDays(2),
				"Side collision at roundabout.",
				"3500.00"
		);

		String tokenA = tokenFor(officerA);
		String tokenB = tokenFor(officerB);

		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(tokenA)))
				.andExpect(status().isOk());

		// Officer B attempts request-information -> 403 CLAIM_NOT_ASSIGNED_TO_YOU
		mockMvc.perform(post("/api/claims/{id}/request-information", claim.id())
						.with(bearer(tokenB))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "Please upload dashcam footage."))))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// Officer B attempts approve -> 403 CLAIM_NOT_ASSIGNED_TO_YOU
		mockMvc.perform(post("/api/claims/{id}/approve", claim.id())
						.with(bearer(tokenB))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "3000.00", "note", "Looks fine"))))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// Officer B attempts reject -> 403 CLAIM_NOT_ASSIGNED_TO_YOU
		mockMvc.perform(post("/api/claims/{id}/reject", claim.id())
						.with(bearer(tokenB))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Outside coverage terms."))))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// Officer B attempts settle -> 403 CLAIM_NOT_ASSIGNED_TO_YOU
		mockMvc.perform(post("/api/claims/{id}/settle", claim.id()).with(bearer(tokenB)))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// Claim remains UNDER_REVIEW assigned to Officer A with zero decisions
		Claim persisted = claimRepository.findById(claim.id()).orElseThrow();
		assertThat(persisted.getStatus()).isEqualTo(ClaimStatus.UNDER_REVIEW);
		assertThat(persisted.getCurrentOfficerId()).isEqualTo(officerA.getId());
		assertThat(decisionRepository.findByClaimIdOrderByDecidedAtAscIdAsc(claim.id())).isEmpty();
	}

	@Test
	void assignedOfficerApprovesAndRejectsClaimsRecordingDecisionAssignmentAndAudit() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);

		String claimantToken = tokenFor(claimant);
		String officerToken = tokenFor(officer);
		LocalDate date = LocalDate.now(clock).minusDays(3);

		ClaimDetailResponse approveTarget = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Rear bumper and trunk damaged.", "3500.00");
		ClaimDetailResponse rejectTarget = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Pre-existing roof wear claim.", "1500.00");

		mockMvc.perform(post("/api/claims/{id}/assign", approveTarget.id()).with(bearer(officerToken)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/assign", rejectTarget.id()).with(bearer(officerToken)))
				.andExpect(status().isOk());

		// AC 5: Approve with settlementAmount (even exceeding estimatedLoss, per spec §5) and optional note
		mockMvc.perform(post("/api/claims/{id}/approve", approveTarget.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"settlementAmount", "3800.00",
								"note", "Repair quote verified with workshop."
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"))
				.andExpect(jsonPath("$.settlementAmount").value("3800.00"))
				.andExpect(jsonPath("$.decision.decision").value("APPROVED"))
				.andExpect(jsonPath("$.decision.settlementAmount").value("3800.00"))
				.andExpect(jsonPath("$.decision.reason").value("Repair quote verified with workshop."))
				.andExpect(jsonPath("$.decision.decidedBy.id").value(officer.getId()))
				.andExpect(jsonPath("$.decision.decidedBy.name").value("Officer One"))
				.andExpect(jsonPath("$.decision.decidedByRole").value("OFFICER"))
				.andExpect(jsonPath("$.allowedActions", contains("SETTLE")));

		// Verify DB decision row and ACTIVE assignment retained for settlement
		ClaimDecision approveDecision = decisionRepository.findTopByClaimIdOrderByDecidedAtDescIdDesc(approveTarget.id()).orElseThrow();
		assertThat(approveDecision.getDecision()).isEqualTo(DecisionType.APPROVED);
		assertThat(approveDecision.getSettlementAmount()).isEqualByComparingTo(new BigDecimal("3800.00"));
		assertThat(approveDecision.getDecidedBy()).isEqualTo(officer.getId());
		assertThat(approveDecision.getDecidedByRole()).isEqualTo(DecisionMakerRole.OFFICER);

		ClaimAssignment activeAfterApprove = assignmentRepository
				.findByClaimIdAndAssignmentStatus(approveTarget.id(), AssignmentStatus.ACTIVE)
				.orElseThrow();
		assertThat(activeAfterApprove.getOfficerId()).isEqualTo(officer.getId());

		// Claimant sees decision details with decidedBy omitted (OQ-10)
		mockMvc.perform(get("/api/claims/{id}", approveTarget.id()).with(bearer(claimantToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.decision.decision").value("APPROVED"))
				.andExpect(jsonPath("$.decision.settlementAmount").value("3800.00"))
				.andExpect(jsonPath("$.decision.decidedBy").doesNotExist());

		AuditLog approveAudit = auditService.findForClaim(approveTarget.id()).stream()
				.filter(a -> AuditAction.CLAIM_APPROVED.name().equals(a.getAction()))
				.findFirst()
				.orElseThrow();
		assertThat(approveAudit.getActorId()).isEqualTo(officer.getId());
		assertThat(approveAudit.getActorRole()).isEqualTo("OFFICER");
		assertThat(approveAudit.getDetails())
				.containsEntry("fromStatus", "UNDER_REVIEW")
				.containsEntry("toStatus", "APPROVED")
				.containsEntry("settlementAmount", "3800.00")
				.containsEntry("decidedByRole", "OFFICER")
				.containsEntry("note", "Repair quote verified with workshop.");

		// AC 7: Reject with mandatory reason -> REJECTED + decision row + assignment COMPLETED + audit
		mockMvc.perform(post("/api/claims/{id}/reject", rejectTarget.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"reason", "Incident occurred before policy start date."
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"))
				.andExpect(jsonPath("$.settlementAmount").value(nullValue()))
				.andExpect(jsonPath("$.decision.decision").value("REJECTED"))
				.andExpect(jsonPath("$.decision.reason").value("Incident occurred before policy start date."))
				.andExpect(jsonPath("$.decision.settlementAmount").value(nullValue()))
				.andExpect(jsonPath("$.decision.decidedBy.id").value(officer.getId()))
				.andExpect(jsonPath("$.decision.decidedByRole").value("OFFICER"))
				.andExpect(jsonPath("$.allowedActions").isEmpty());

		ClaimDecision rejectDecision = decisionRepository.findTopByClaimIdOrderByDecidedAtDescIdDesc(rejectTarget.id()).orElseThrow();
		assertThat(rejectDecision.getDecision()).isEqualTo(DecisionType.REJECTED);
		assertThat(rejectDecision.getSettlementAmount()).isNull();
		assertThat(rejectDecision.getDecisionReason()).isEqualTo("Incident occurred before policy start date.");

		List<ClaimAssignment> rejectAssignments = assignmentRepository.findByClaimIdOrderByAssignedAtDescIdDesc(rejectTarget.id());
		assertThat(rejectAssignments).hasSize(1);
		assertThat(rejectAssignments.getFirst().getAssignmentStatus()).isEqualTo(AssignmentStatus.COMPLETED);
		assertThat(rejectAssignments.getFirst().getReleasedAt()).isNotNull();

		AuditLog rejectAudit = auditService.findForClaim(rejectTarget.id()).stream()
				.filter(a -> AuditAction.CLAIM_REJECTED.name().equals(a.getAction()))
				.findFirst()
				.orElseThrow();
		assertThat(rejectAudit.getDetails())
				.containsEntry("fromStatus", "UNDER_REVIEW")
				.containsEntry("toStatus", "REJECTED")
				.containsEntry("reason", "Incident occurred before policy start date.")
				.containsEntry("decidedByRole", "OFFICER");
	}

	@Test
	void validatesApprovalAmountsRejectionReasonAndClaimantRbac() throws Exception {
		User claimant = createUser("Claimant", "c@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer", "o@example.test", "Password123!", UserRole.OFFICER);

		String claimantToken = tokenFor(claimant);
		String officerToken = tokenFor(officer);
		ClaimDetailResponse claim = submitClaim(
				claimantToken,
				ClaimType.MOTOR,
				"XA",
				LocalDate.now(clock).minusDays(1),
				"Validation test claim.",
				"1000.00"
		);
		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(officerToken)))
				.andExpect(status().isOk());

		// AC 6: Missing, zero, negative, and >2 decimals settlementAmount -> 400 VALIDATION_FAILED
		for (String invalidBody : List.of(
				"{}",
				"{\"settlementAmount\":\"0.00\"}",
				"{\"settlementAmount\":\"-50.00\"}",
				"{\"settlementAmount\":\"100.123\"}"
		)) {
			mockMvc.perform(post("/api/claims/{id}/approve", claim.id())
							.with(bearer(officerToken))
							.contentType(MediaType.APPLICATION_JSON)
							.content(invalidBody))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
					.andExpect(jsonPath("$.errors[*].field", hasItem("settlementAmount")));
		}

		// OQ-12: Blank or too-short reject reason -> 400 VALIDATION_FAILED
		for (String invalidReject : List.of("{\"reason\":\"   \"}", "{\"reason\":\"no\"}")) {
			mockMvc.perform(post("/api/claims/{id}/reject", claim.id())
							.with(bearer(officerToken))
							.contentType(MediaType.APPLICATION_JSON)
							.content(invalidReject))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
					.andExpect(jsonPath("$.errors[*].field", hasItem("reason")));
		}

		// Claimant calling approve or reject -> 403 FORBIDDEN
		mockMvc.perform(post("/api/claims/{id}/approve", claim.id())
						.with(bearer(claimantToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "500.00"))))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		mockMvc.perform(post("/api/claims/{id}/reject", claim.id())
						.with(bearer(claimantToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Trying to reject my own claim"))))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// Non-existent claim -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(post("/api/claims/{id}/approve", 999999L)
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "500.00"))))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));
	}
}
