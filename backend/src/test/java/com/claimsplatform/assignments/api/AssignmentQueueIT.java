package com.claimsplatform.assignments.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class AssignmentQueueIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ClaimLifecycleService lifecycleService;

	@Autowired
	private Clock clock;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void cleanUp() {
		jdbcTemplate.execute("TRUNCATE TABLE audit_log, claim_assignments, claims, users RESTART IDENTITY CASCADE");
	}

	/**
	 * Mandatory Test #3 (code-standards.md §8.2, claim-assignment.md AC 1):
	 * Two different officers see the exact same PENDING_ASSIGNMENT queue ordered oldest first,
	 * excluding assigned and withdrawn claims.
	 */
	@Test
	void officerSeesSharedPendingQueue() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer Alpha", "officera@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer Beta", "officerb@example.test", "Password123!", UserRole.OFFICER);
		String claimantToken = tokenFor(claimant);
		LocalDate date = LocalDate.now(clock).minusDays(3);

		ClaimDetailResponse oldestPending = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Oldest pending claim in queue.", "1000.00");
		ClaimDetailResponse assignedClaim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Claim already picked up by officer.", "2000.00");
		ClaimDetailResponse withdrawnClaim = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Claim withdrawn by claimant.", "3000.00");
		ClaimDetailResponse newerPending = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Newer pending claim in queue.", "4000.00");

		lifecycleService.pickUpAtomically(assignedClaim.id(), officerA.getId());
		lifecycleService.withdrawAtomically(withdrawnClaim.id(), claimant.getId(), "Withdrawn privately");

		MvcResult officerAResult = mockMvc.perform(get("/api/assignments/queue").with(bearer(tokenFor(officerA))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[0].id").value(oldestPending.id()))
				.andExpect(jsonPath("$.content[0].status").value("PENDING_ASSIGNMENT"))
				.andExpect(jsonPath("$.content[0].claimantName").value("Aisha Rahman"))
				.andExpect(jsonPath("$.content[0].currentOfficerName").value(nullValue()))
				.andExpect(jsonPath("$.content[1].id").value(newerPending.id()))
				.andExpect(jsonPath("$.content[1].status").value("PENDING_ASSIGNMENT"))
				.andReturn();

		MvcResult officerBResult = mockMvc.perform(get("/api/assignments/queue").with(bearer(tokenFor(officerB))))
				.andExpect(status().isOk())
				.andReturn();

		assertThat(officerBResult.getResponse().getContentAsString())
				.isEqualTo(officerAResult.getResponse().getContentAsString());
	}

	@Test
	void queueSupportsTypeAndMarketFiltersAllowsManagerAndRejectsClaimantWith403() throws Exception {
		User claimant = createUser("Claimant One", "c1@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager1@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String officerToken = tokenFor(officer);
		String managerToken = tokenFor(manager);

		// Empty queue -> 200 with empty content
		mockMvc.perform(get("/api/assignments/queue").with(bearer(officerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(0))
				.andExpect(jsonPath("$.content", empty()));

		LocalDate date = LocalDate.now(clock).minusDays(1);
		ClaimDetailResponse motorXa = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Motor claim in market XA.", "1500.00");
		submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Property claim in market XB.", "2500.00");

		// Manager can view queue and filter by type & market
		mockMvc.perform(get("/api/assignments/queue")
						.param("type", "MOTOR")
						.param("market", "xa")
						.with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].id").value(motorXa.id()));

		// Claimant calling queue -> 403 FORBIDDEN
		mockMvc.perform(get("/api/assignments/queue").with(bearer(claimantToken)))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));
	}
}
