package com.claimsplatform.claims.api;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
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
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

class ClaimAccessIT extends AbstractIntegrationTest {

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
	 * Mandatory Test #1 (code-standards.md §8.2, claim-submission.md AC 5):
	 * Claimant A cannot read or list Claimant B's claim (404 CLAIM_NOT_FOUND).
	 */
	@Test
	void claimantCannotReadAnotherClaimantsClaim() throws Exception {
		User claimantA = createUser("Claimant A", "claimanta@example.test", "Password123!", UserRole.CLAIMANT);
		User claimantB = createUser("Claimant B", "claimantb@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);

		String tokenA = tokenFor(claimantA);
		String tokenB = tokenFor(claimantB);
		LocalDate date = LocalDate.now(clock).minusDays(3);

		ClaimDetailResponse claimA = submitClaim(tokenA, ClaimType.MOTOR, "XA", date, "Claimant A bumper damage.", "1200.00");
		ClaimDetailResponse claimB = submitClaim(tokenB, ClaimType.PROPERTY, "XB", date, "Claimant B water leak damage.", "2500.00");

		// Assign claim A so we also verify OQ-10 officer masking on Claimant A's own detail view
		lifecycleService.pickUpAtomically(claimA.id(), officer.getId());

		// Claimant A reading Claimant B's claim -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(get("/api/claims/{id}", claimB.id()).with(bearer(tokenA)))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));

		// Claimant A listing claims -> only Claim A, with staff-only name fields null
		mockMvc.perform(get("/api/claims").with(bearer(tokenA)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].id").value(claimA.id()))
				.andExpect(jsonPath("$.content[0].claimantName").value(nullValue()))
				.andExpect(jsonPath("$.content[0].currentOfficerName").value(nullValue()));

		// Claimant A reading own assigned claim -> 200, officer masked as "Claims officer" (OQ-10)
		mockMvc.perform(get("/api/claims/{id}", claimA.id()).with(bearer(tokenA)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(claimA.id()))
				.andExpect(jsonPath("$.currentOfficer.id").value(nullValue()))
				.andExpect(jsonPath("$.currentOfficer.name").value("Claims officer"))
				.andExpect(jsonPath("$.allowedActions", contains("UPLOAD_DOCUMENT")));
	}

	@Test
	void ac6ClaimantListIsNewestFirstPaginatedCapsSizeAndRejectsUnknownSort() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		String token = tokenFor(claimant);
		LocalDate date = LocalDate.now(clock).minusDays(1);

		ClaimDetailResponse first = submitClaim(token, ClaimType.MOTOR, "XA", date, "First incident description text.", "500.00");
		ClaimDetailResponse second = submitClaim(token, ClaimType.PROPERTY, "XB", date, "Second incident description text.", "900.00");

		mockMvc.perform(get("/api/claims")
						.param("page", "0")
						.param("size", "250")
						.with(bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.size").value(100))
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[0].id").value(second.id()))
				.andExpect(jsonPath("$.content[1].id").value(first.id()));

		mockMvc.perform(get("/api/claims")
						.param("sort", "estimatedLoss,asc")
						.with(bearer(token)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].id").value(first.id()))
				.andExpect(jsonPath("$.content[1].id").value(second.id()));

		mockMvc.perform(get("/api/claims")
						.param("sort", "unknownField,desc")
						.with(bearer(token)))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("sort")));
	}

	@Test
	void ac7AndAc8OfficerSeesAssignedClaimsInListQueueAndOwnInDetailAndGets403OnOthers() throws Exception {
		User claimant = createUser("Claimant One", "c1@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer Alpha", "officera@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer Beta", "officerb@example.test", "Password123!", UserRole.OFFICER);

		String claimantToken = tokenFor(claimant);
		String tokenA = tokenFor(officerA);
		LocalDate date = LocalDate.now(clock).minusDays(2);

		ClaimDetailResponse queued = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Queued pending claim description.", "1000.00");
		ClaimDetailResponse ownedActive = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Officer A active review claim.", "2000.00");
		ClaimDetailResponse ownedSettled = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Officer A settled historical claim.", "3000.00");
		ClaimDetailResponse otherOfficers = submitClaim(claimantToken, ClaimType.PROPERTY, "XC", date, "Officer B assigned review claim.", "4000.00");

		lifecycleService.pickUpAtomically(ownedActive.id(), officerA.getId());
		lifecycleService.pickUpAtomically(ownedSettled.id(), officerA.getId());
		lifecycleService.approve(ownedSettled.id(), new BigDecimal("2800.00"), UserRole.OFFICER);
		lifecycleService.settle(ownedSettled.id(), officerA.getId());
		lifecycleService.pickUpAtomically(otherOfficers.id(), officerB.getId());

		// Officer A list (both with scope=assigned and without scope) returns only Officer A's claims across statuses
		mockMvc.perform(get("/api/claims")
						.param("scope", "assigned")
						.param("officerId", officerB.getId().toString())
						.with(bearer(tokenA)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[*].id", containsInAnyOrder(ownedActive.id().intValue(), ownedSettled.id().intValue())))
				.andExpect(jsonPath("$.content[0].claimantName").value("Claimant One"))
				.andExpect(jsonPath("$.content[0].currentOfficerName").value("Officer Alpha"));

		// Officer A reading queued claim -> 200 with ASSIGN allowedAction
		mockMvc.perform(get("/api/claims/{id}", queued.id()).with(bearer(tokenA)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.allowedActions", contains("ASSIGN")));

		// Officer A reading own active claim -> 200 with officer assessment actions
		mockMvc.perform(get("/api/claims/{id}", ownedActive.id()).with(bearer(tokenA)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.currentOfficer.id").value(officerA.getId()))
				.andExpect(jsonPath("$.currentOfficer.name").value("Officer Alpha"))
				.andExpect(jsonPath("$.allowedActions", containsInAnyOrder("REQUEST_INFORMATION", "APPROVE", "REJECT", "RELEASE")));

		// Officer A reading Officer B's claim -> 403 CLAIM_NOT_ASSIGNED_TO_YOU
		mockMvc.perform(get("/api/claims/{id}", otherOfficers.id()).with(bearer(tokenA)))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// Missing claim -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(get("/api/claims/{id}", 999999L).with(bearer(tokenA)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));
	}

	@Test
	void ac9AndAc10ManagerSearchesAndFiltersAllClaimsAndSeesManagerAllowedActions() throws Exception {
		User claimantA = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User claimantB = createUser("David Lim", "david@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager1@example.test", "Password123!", UserRole.MANAGER);

		LocalDate date = LocalDate.now(clock).minusDays(5);
		ClaimDetailResponse aMotor = submitClaim(tokenFor(claimantA), ClaimType.MOTOR, "XA", date, "Motor collision on highway exit.", "4500.00");
		ClaimDetailResponse bProperty = submitClaim(tokenFor(claimantB), ClaimType.PROPERTY, "XB", date, "Storm water entered garage floor.", "7200.00");

		lifecycleService.pickUpAtomically(aMotor.id(), officer.getId());

		String managerToken = tokenFor(manager);

		// Filter by status + type + reference prefix q
		String refPrefix = aMotor.claimReference().substring(0, 8);
		mockMvc.perform(get("/api/claims")
						.param("status", "UNDER_REVIEW")
						.param("type", "MOTOR")
						.param("q", refPrefix)
						.with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].id").value(aMotor.id()))
				.andExpect(jsonPath("$.content[0].claimantName").value("Aisha Rahman"))
				.andExpect(jsonPath("$.content[0].currentOfficerName").value("Officer One"));

		// Filter by claimant name via q
		mockMvc.perform(get("/api/claims")
						.param("q", "david")
						.with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].id").value(bProperty.id()));

		// Filter by officerId + repeatable status
		mockMvc.perform(get("/api/claims")
						.param("officerId", officer.getId().toString())
						.param("status", "UNDER_REVIEW")
						.param("status", "APPROVED")
						.with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].id").value(aMotor.id()));

		// Manager detail view shows manager allowedActions
		mockMvc.perform(get("/api/claims/{id}", aMotor.id()).with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.allowedActions", containsInAnyOrder("APPROVE", "REJECT", "REASSIGN")));

		mockMvc.perform(get("/api/claims/{id}", bProperty.id()).with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.allowedActions", empty()));
	}
}
