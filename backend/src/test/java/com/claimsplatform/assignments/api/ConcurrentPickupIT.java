package com.claimsplatform.assignments.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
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
import java.util.concurrent.Callable;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ConcurrentPickupIT extends AbstractIntegrationTest {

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
	 * Mandatory Test #4 (code-standards.md §8.2, claim-assignment.md AC 3, ADR-0005):
	 * Two officers call POST /api/claims/{id}/assign concurrently via CountDownLatch against Testcontainers PostgreSQL;
	 * exactly one succeeds (200) and the other loses cleanly (409 CLAIM_ALREADY_ASSIGNED),
	 * with exactly one ACTIVE assignment row and one CLAIM_ASSIGNED audit row.
	 */
	@Test
	void onlyOneOfTwoConcurrentPickupsSucceeds() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer Alpha", "officera@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer Beta", "officerb@example.test", "Password123!", UserRole.OFFICER);

		ClaimDetailResponse claim = submitClaim(
				tokenFor(claimant),
				ClaimType.MOTOR,
				"XA",
				LocalDate.now(clock).minusDays(2),
				"Rear collision at roundabout; tail lights broken.",
				"3200.00"
		);

		String tokenA = tokenFor(officerA);
		String tokenB = tokenFor(officerB);

		CountDownLatch ready = new CountDownLatch(2);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(2);

		record PickupAttempt(Long officerId, int statusCode, String body, String contentType) {
		}

		Callable<PickupAttempt> attemptA = () -> {
			ready.countDown();
			assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
			MvcResult res = mockMvc.perform(post("/api/claims/{id}/assign", claim.id())
							.with(bearer(tokenA)))
					.andReturn();
			return new PickupAttempt(
					officerA.getId(),
					res.getResponse().getStatus(),
					res.getResponse().getContentAsString(),
					res.getResponse().getContentType()
			);
		};
		Callable<PickupAttempt> attemptB = () -> {
			ready.countDown();
			assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
			MvcResult res = mockMvc.perform(post("/api/claims/{id}/assign", claim.id())
							.with(bearer(tokenB)))
					.andReturn();
			return new PickupAttempt(
					officerB.getId(),
					res.getResponse().getStatus(),
					res.getResponse().getContentAsString(),
					res.getResponse().getContentType()
			);
		};

		try {
			Future<PickupAttempt> futureA = pool.submit(attemptA);
			Future<PickupAttempt> futureB = pool.submit(attemptB);

			assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
			start.countDown();

			List<PickupAttempt> results = List.of(
					futureA.get(15, TimeUnit.SECONDS),
					futureB.get(15, TimeUnit.SECONDS)
			);

			List<PickupAttempt> winners = results.stream().filter(r -> r.statusCode() == 200).toList();
			List<PickupAttempt> losers = results.stream().filter(r -> r.statusCode() == 409).toList();

			assertThat(winners).hasSize(1);
			assertThat(losers).hasSize(1);

			PickupAttempt winner = winners.getFirst();
			PickupAttempt loser = losers.getFirst();

			ClaimDetailResponse winnerResponse = jsonMapper.readValue(winner.body(), ClaimDetailResponse.class);
			assertThat(winnerResponse.status()).isEqualTo(ClaimStatus.UNDER_REVIEW);
			assertThat(winnerResponse.currentOfficer()).isNotNull();
			assertThat(winnerResponse.currentOfficer().id()).isEqualTo(winner.officerId());

			JsonNode loserProblem = jsonMapper.readTree(loser.body());
			assertThat(loser.contentType()).contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
			assertThat(loserProblem.path("code").asString()).isEqualTo("CLAIM_ALREADY_ASSIGNED");

			Claim persisted = claimRepository.findById(claim.id()).orElseThrow();
			assertThat(persisted.getStatus()).isEqualTo(ClaimStatus.UNDER_REVIEW);
			assertThat(persisted.getCurrentOfficerId()).isEqualTo(winner.officerId());
			assertThat(persisted.getVersion()).isEqualTo(1L);

			List<ClaimAssignment> assignments = assignmentRepository.findByClaimIdOrderByAssignedAtDescIdDesc(claim.id());
			assertThat(assignments).hasSize(1);
			ClaimAssignment active = assignments.getFirst();
			assertThat(active.getAssignmentStatus()).isEqualTo(AssignmentStatus.ACTIVE);
			assertThat(active.getOfficerId()).isEqualTo(winner.officerId());
			assertThat(active.getAssignedBy()).isEqualTo(winner.officerId());

			List<AuditLog> assignAudits = auditService.findForClaim(claim.id()).stream()
					.filter(a -> AuditAction.CLAIM_ASSIGNED.name().equals(a.getAction()))
					.toList();
			assertThat(assignAudits).hasSize(1);
			assertThat(assignAudits.getFirst().getActorId()).isEqualTo(winner.officerId());
			assertThat(assignAudits.getFirst().getActorRole()).isEqualTo("OFFICER");
			assertThat(assignAudits.getFirst().getDetails())
					.containsEntry("fromStatus", "PENDING_ASSIGNMENT")
					.containsEntry("toStatus", "UNDER_REVIEW")
					.containsEntry("officerId", winner.officerId().intValue());
		} finally {
			pool.shutdownNow();
		}
	}

	@Test
	void ac2Ac4AndAuthorizationRulesEnforcedOnAssignEndpoint() throws Exception {
		User claimant = createUser("Claimant", "c@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer A", "oa@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer B", "ob@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager", "m@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String tokenA = tokenFor(officerA);
		String tokenB = tokenFor(officerB);
		LocalDate date = LocalDate.now(clock).minusDays(1);

		ClaimDetailResponse claim1 = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Claim 1 for pickup test.", "1500.00");
		ClaimDetailResponse withdrawnClaim = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Claim 2 to be withdrawn.", "2000.00");
		lifecycleService.withdrawAtomically(withdrawnClaim.id(), claimant.getId(), "Withdrawn before pickup");

		// Claimant and Manager cannot pick up claims -> 403 FORBIDDEN (ASG-10)
		mockMvc.perform(post("/api/claims/{id}/assign", claim1.id()).with(bearer(claimantToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		mockMvc.perform(post("/api/claims/{id}/assign", claim1.id()).with(bearer(tokenFor(manager))))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// AC 2: Officer A picks up claim1 -> 200 UNDER_REVIEW
		mockMvc.perform(post("/api/claims/{id}/assign", claim1.id()).with(bearer(tokenA)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
				.andExpect(jsonPath("$.currentOfficer.id").value(officerA.getId()))
				.andExpect(jsonPath("$.currentOfficer.name").value("Officer A"))
				.andExpect(jsonPath("$.allowedActions", containsInAnyOrder("REQUEST_INFORMATION", "APPROVE", "REJECT", "RELEASE")));

		// Queue no longer contains claim1
		mockMvc.perform(get("/api/assignments/queue").with(bearer(tokenB)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(0));

		// AC 4: Already assigned -> 409 CLAIM_ALREADY_ASSIGNED
		mockMvc.perform(post("/api/claims/{id}/assign", claim1.id()).with(bearer(tokenB)))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_ALREADY_ASSIGNED"));

		// AC 4: Withdrawn claim -> 409 INVALID_STATE_TRANSITION
		mockMvc.perform(post("/api/claims/{id}/assign", withdrawnClaim.id()).with(bearer(tokenB)))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

		// Missing claim -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(post("/api/claims/{id}/assign", 999999L).with(bearer(tokenB)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));
	}
}
