package com.claimsplatform.decisions.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import com.claimsplatform.claims.domain.ClaimInformationRequest;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.claims.domain.InformationRequestStatus;
import com.claimsplatform.claims.infrastructure.ClaimInformationRequestRepository;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

class ManagerDecisionIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private ClaimDecisionRepository decisionRepository;

	@Autowired
	private ClaimInformationRequestRepository informationRequestRepository;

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
	 * Mandatory Test #5 (code-standards.md §8.2, claim-assessment.md AC 8 & AC 9, OQ-01):
	 * Manager can approve an UNDER_REVIEW claim assigned to any officer, and can override/reject or approve
	 * an INFORMATION_REQUESTED claim closing the open request and recording decidedBy = manager / MANAGER.
	 */
	@Test
	void managerCanApproveAndRejectAnyClaim() throws Exception {
		User claimant = createUser("Claimant A", "ca@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer Alpha", "oa@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "m1@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String officerToken = tokenFor(officer);
		String managerToken = tokenFor(manager);
		LocalDate date = LocalDate.now(clock).minusDays(2);

		ClaimDetailResponse underReviewClaim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Claim 1 under review by officer.", "3000.00");
		ClaimDetailResponse infoReqRejectClaim = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Claim 2 waiting for info, manager rejects.", "5000.00");
		ClaimDetailResponse infoReqApproveClaim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Claim 3 waiting for info, manager approves.", "2200.00");

		for (Long id : List.of(underReviewClaim.id(), infoReqRejectClaim.id(), infoReqApproveClaim.id())) {
			mockMvc.perform(post("/api/claims/{id}/assign", id).with(bearer(officerToken)))
					.andExpect(status().isOk());
		}

		// Move claim 2 and claim 3 to INFORMATION_REQUESTED
		for (Long id : List.of(infoReqRejectClaim.id(), infoReqApproveClaim.id())) {
			mockMvc.perform(post("/api/claims/{id}/request-information", id)
							.with(bearer(officerToken))
							.contentType(MediaType.APPLICATION_JSON)
							.content(jsonMapper.writeValueAsString(Map.of("message", "Please provide supporting receipts."))))
					.andExpect(status().isOk());
		}

		// AC 8: Manager approves Officer's UNDER_REVIEW claim
		mockMvc.perform(post("/api/claims/{id}/approve", underReviewClaim.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"settlementAmount", "2750.00",
								"note", "Manager expedited approval."
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"))
				.andExpect(jsonPath("$.settlementAmount").value("2750.00"))
				.andExpect(jsonPath("$.decision.decision").value("APPROVED"))
				.andExpect(jsonPath("$.decision.decidedBy.id").value(manager.getId()))
				.andExpect(jsonPath("$.decision.decidedBy.name").value("Manager One"))
				.andExpect(jsonPath("$.decision.decidedByRole").value("MANAGER"));

		ClaimDecision approvedDecision = decisionRepository.findTopByClaimIdOrderByDecidedAtDescIdDesc(underReviewClaim.id()).orElseThrow();
		assertThat(approvedDecision.getDecision()).isEqualTo(DecisionType.APPROVED);
		assertThat(approvedDecision.getSettlementAmount()).isEqualByComparingTo(new BigDecimal("2750.00"));
		assertThat(approvedDecision.getDecidedBy()).isEqualTo(manager.getId());
		assertThat(approvedDecision.getDecidedByRole()).isEqualTo(DecisionMakerRole.MANAGER);

		// AC 9 / OQ-01: Manager rejects INFORMATION_REQUESTED claim -> open request becomes CLOSED + assignment COMPLETED
		mockMvc.perform(post("/api/claims/{id}/reject", infoReqRejectClaim.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"reason", "Policy was cancelled prior to incident date."
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("REJECTED"))
				.andExpect(jsonPath("$.openInformationRequest").value(nullValue()))
				.andExpect(jsonPath("$.decision.decision").value("REJECTED"))
				.andExpect(jsonPath("$.decision.decidedBy.id").value(manager.getId()))
				.andExpect(jsonPath("$.decision.decidedByRole").value("MANAGER"));

		ClaimDecision rejectedDecision = decisionRepository.findTopByClaimIdOrderByDecidedAtDescIdDesc(infoReqRejectClaim.id()).orElseThrow();
		assertThat(rejectedDecision.getDecidedBy()).isEqualTo(manager.getId());
		assertThat(rejectedDecision.getDecidedByRole()).isEqualTo(DecisionMakerRole.MANAGER);

		List<ClaimInformationRequest> closedReqs = informationRequestRepository.findByClaimIdOrderByRequestedAtAscIdAsc(infoReqRejectClaim.id());
		assertThat(closedReqs).hasSize(1);
		assertThat(closedReqs.getFirst().getStatus()).isEqualTo(InformationRequestStatus.CLOSED);

		List<ClaimAssignment> rejectAssignments = assignmentRepository.findByClaimIdOrderByAssignedAtDescIdDesc(infoReqRejectClaim.id());
		assertThat(rejectAssignments.getFirst().getAssignmentStatus()).isEqualTo(AssignmentStatus.COMPLETED);

		AuditLog rejectOverrideAudit = auditService.findForClaim(infoReqRejectClaim.id()).stream()
				.filter(a -> AuditAction.CLAIM_REJECTED.name().equals(a.getAction()))
				.findFirst()
				.orElseThrow();
		assertThat(rejectOverrideAudit.getActorId()).isEqualTo(manager.getId());
		assertThat(rejectOverrideAudit.getActorRole()).isEqualTo("MANAGER");
		assertThat(rejectOverrideAudit.getDetails())
				.containsEntry("fromStatus", "INFORMATION_REQUESTED")
				.containsEntry("toStatus", "REJECTED")
				.containsEntry("decidedByRole", "MANAGER")
				.containsEntry("closedRequestId", closedReqs.getFirst().getId().intValue())
				.containsEntry("closedByDecision", true)
				.containsEntry("override", true);

		// AC 9 / OQ-01: Manager approves INFORMATION_REQUESTED claim -> open request becomes CLOSED
		mockMvc.perform(post("/api/claims/{id}/approve", infoReqApproveClaim.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "2000.00"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"))
				.andExpect(jsonPath("$.openInformationRequest").value(nullValue()));

		ClaimInformationRequest closedOnApprove = informationRequestRepository
				.findByClaimIdOrderByRequestedAtAscIdAsc(infoReqApproveClaim.id())
				.getFirst();
		assertThat(closedOnApprove.getStatus()).isEqualTo(InformationRequestStatus.CLOSED);
	}

	@Test
	void concurrentOfficerApproveAndManagerRejectProducesSingleWinnerAnd409ForLoser() throws Exception {
		User claimant = createUser("Claimant Race", "race@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer Race", "orace@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager Race", "mrace@example.test", "Password123!", UserRole.MANAGER);

		ClaimDetailResponse claim = submitClaim(
				tokenFor(claimant),
				ClaimType.MOTOR,
				"XA",
				LocalDate.now(clock).minusDays(1),
				"Concurrent decision race claim.",
				"1800.00"
		);
		String officerToken = tokenFor(officer);
		String managerToken = tokenFor(manager);

		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(officerToken)))
				.andExpect(status().isOk());

		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			Future<MvcResult> officerFuture = pool.submit(() -> {
				ready.countDown();
				start.await(5, TimeUnit.SECONDS);
				return mockMvc.perform(post("/api/claims/{id}/approve", claim.id())
								.with(bearer(officerToken))
								.contentType(MediaType.APPLICATION_JSON)
								.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "1700.00"))))
						.andReturn();
			});
			Future<MvcResult> managerFuture = pool.submit(() -> {
				ready.countDown();
				start.await(5, TimeUnit.SECONDS);
				return mockMvc.perform(post("/api/claims/{id}/reject", claim.id())
								.with(bearer(managerToken))
								.contentType(MediaType.APPLICATION_JSON)
								.content(jsonMapper.writeValueAsString(Map.of("reason", "Manager rejects concurrently."))))
						.andReturn();
			});

			assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
			start.countDown();

			MvcResult officerResult = officerFuture.get(15, TimeUnit.SECONDS);
			MvcResult managerResult = managerFuture.get(15, TimeUnit.SECONDS);

			List<Integer> statuses = List.of(
					officerResult.getResponse().getStatus(),
					managerResult.getResponse().getStatus()
			);
			assertThat(statuses).containsExactlyInAnyOrder(200, 409);

			MvcResult loser = officerResult.getResponse().getStatus() == 409 ? officerResult : managerResult;
			String loserCode = jsonMapper.readTree(loser.getResponse().getContentAsString()).get("code").asString();
			assertThat(loserCode).isIn("CONCURRENT_MODIFICATION", "INVALID_STATE_TRANSITION");

			assertThat(decisionRepository.findByClaimIdOrderByDecidedAtAscIdAsc(claim.id())).hasSize(1);
		} finally {
			pool.shutdownNow();
		}
	}
}
