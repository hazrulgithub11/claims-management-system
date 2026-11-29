package com.claimsplatform.management.api;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

class ReportingAndLiabilityIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private Clock clock;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void cleanUp() {
		jdbcTemplate.execute(
				"TRUNCATE TABLE audit_log, claim_decisions, claim_information_requests, claim_documents, claim_assignments, claims, users RESTART IDENTITY CASCADE"
		);
	}

	@Test
	void liabilityExposureComputesExactPerCurrencyTotalsAndBreakdownsExcludingRejectedAndWithdrawn() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String officerToken = tokenFor(officer);
		String managerToken = tokenFor(manager);
		LocalDate date = LocalDate.now(clock).minusDays(3);

		// --- Market XA (USD) ---
		// PENDING_ASSIGNMENT MOTOR: est 1234.56
		submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Pending USD motor.", "1234.56");

		// UNDER_REVIEW PROPERTY: est 2345.67
		ClaimDetailResponse usdUnderReview = submitClaim(claimantToken, ClaimType.PROPERTY, "XA", date, "Under review USD property.", "2345.67");
		mockMvc.perform(post("/api/claims/{id}/assign", usdUnderReview.id()).with(bearer(officerToken))).andExpect(status().isOk());

		// INFORMATION_REQUESTED MOTOR: est 3456.78
		ClaimDetailResponse usdInfoReq = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Info requested USD motor.", "3456.78");
		mockMvc.perform(post("/api/claims/{id}/assign", usdInfoReq.id()).with(bearer(officerToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/request-information", usdInfoReq.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "Provide photo evidence."))))
				.andExpect(status().isOk());

		// APPROVED MOTOR: est 5000.00 (must NOT be in openEstimated!), settlement 4100.25 (in approvedNotSettled + totalApproved)
		ClaimDetailResponse usdApproved = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Approved USD motor.", "5000.00");
		mockMvc.perform(post("/api/claims/{id}/assign", usdApproved.id()).with(bearer(officerToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", usdApproved.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "4100.25"))))
				.andExpect(status().isOk());

		// SETTLED PROPERTY: est 8000.00, settlement 7250.50 (in totalApproved + totalSettled; NOT in outstanding!)
		ClaimDetailResponse usdSettled = submitClaim(claimantToken, ClaimType.PROPERTY, "XA", date, "Settled USD property.", "8000.00");
		mockMvc.perform(post("/api/claims/{id}/assign", usdSettled.id()).with(bearer(officerToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", usdSettled.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "7250.50"))))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/settle", usdSettled.id()).with(bearer(officerToken))).andExpect(status().isOk());

		// REJECTED MOTOR: est 9999.99 -> MUST contribute 0.00 to EVERY exposure metric!
		ClaimDetailResponse usdRejected = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Rejected USD motor.", "9999.99");
		mockMvc.perform(post("/api/claims/{id}/assign", usdRejected.id()).with(bearer(officerToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/reject", usdRejected.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Claim excluded under policy terms."))))
				.andExpect(status().isOk());

		// WITHDRAWN PROPERTY: est 8888.88 -> MUST contribute 0.00 to EVERY exposure metric!
		ClaimDetailResponse usdWithdrawn = submitClaim(claimantToken, ClaimType.PROPERTY, "XA", date, "Withdrawn USD property.", "8888.88");
		mockMvc.perform(post("/api/claims/{id}/withdraw", usdWithdrawn.id())
						.with(bearer(claimantToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Withdrawn after independent repair."))))
				.andExpect(status().isOk());

		// --- Market XB (EUR) ---
		// UNDER_REVIEW MOTOR: est 1500.10
		ClaimDetailResponse eurUnderReview = submitClaim(claimantToken, ClaimType.MOTOR, "XB", date, "Under review EUR motor.", "1500.10");
		mockMvc.perform(post("/api/claims/{id}/assign", eurUnderReview.id()).with(bearer(officerToken))).andExpect(status().isOk());

		// APPROVED PROPERTY: est 2900.00, settlement 2200.40
		ClaimDetailResponse eurApproved = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", date, "Approved EUR property.", "2900.00");
		mockMvc.perform(post("/api/claims/{id}/assign", eurApproved.id()).with(bearer(officerToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", eurApproved.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "2200.40"))))
				.andExpect(status().isOk());

		// Expected USD totals:
		//   openEstimatedExposure = 1234.56 + 2345.67 + 3456.78 = 7037.01 (openClaimCount = 3)
		//   approvedNotSettled    = 4100.25 (approvedNotSettledCount = 1)
		//   outstandingExposure   = 7037.01 + 4100.25 = 11137.26
		//   totalApprovedSettlement = 4100.25 + 7250.50 = 11350.75
		//   totalSettled          = 7250.50
		// Expected EUR totals:
		//   openEstimatedExposure = 1500.10 (openClaimCount = 1)
		//   approvedNotSettled    = 2200.40 (approvedNotSettledCount = 1)
		//   outstandingExposure   = 1500.10 + 2200.40 = 3700.50
		//   totalApprovedSettlement = 2200.40
		//   totalSettled          = 0.00

		// AC 1 & AC 2: default groupBy=none
		mockMvc.perform(get("/api/management/liability-exposure").with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.generatedAt").isNotEmpty())
				.andExpect(jsonPath("$.totals", hasSize(2)))
				.andExpect(jsonPath("$.totals[0].currency").value("EUR"))
				.andExpect(jsonPath("$.totals[0].openEstimatedExposure").value("1500.10"))
				.andExpect(jsonPath("$.totals[0].approvedNotSettled").value("2200.40"))
				.andExpect(jsonPath("$.totals[0].outstandingExposure").value("3700.50"))
				.andExpect(jsonPath("$.totals[0].totalApprovedSettlement").value("2200.40"))
				.andExpect(jsonPath("$.totals[0].totalSettled").value("0.00"))
				.andExpect(jsonPath("$.totals[0].openClaimCount").value(1))
				.andExpect(jsonPath("$.totals[0].approvedNotSettledCount").value(1))
				.andExpect(jsonPath("$.totals[1].currency").value("USD"))
				.andExpect(jsonPath("$.totals[1].openEstimatedExposure").value("7037.01"))
				.andExpect(jsonPath("$.totals[1].approvedNotSettled").value("4100.25"))
				.andExpect(jsonPath("$.totals[1].outstandingExposure").value("11137.26"))
				.andExpect(jsonPath("$.totals[1].totalApprovedSettlement").value("11350.75"))
				.andExpect(jsonPath("$.totals[1].totalSettled").value("7250.50"))
				.andExpect(jsonPath("$.totals[1].openClaimCount").value(3))
				.andExpect(jsonPath("$.totals[1].approvedNotSettledCount").value(1))
				.andExpect(jsonPath("$.breakdown", hasSize(0)));

		// AC 3: groupBy=market
		mockMvc.perform(get("/api/management/liability-exposure")
						.param("groupBy", "market")
						.with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.breakdown", hasSize(2)))
				.andExpect(jsonPath("$.breakdown[0].group").value("XA"))
				.andExpect(jsonPath("$.breakdown[0].currency").value("USD"))
				.andExpect(jsonPath("$.breakdown[0].outstandingExposure").value("11137.26"))
				.andExpect(jsonPath("$.breakdown[1].group").value("XB"))
				.andExpect(jsonPath("$.breakdown[1].currency").value("EUR"))
				.andExpect(jsonPath("$.breakdown[1].outstandingExposure").value("3700.50"));

		// AC 3: groupBy=claimType
		// MOTOR EUR: open=1500.10, approved=0.00, outstanding=1500.10
		// MOTOR USD: open=1234.56+3456.78=4691.34, approved=4100.25, outstanding=8791.59, totalApproved=4100.25, totalSettled=0.00
		// PROPERTY EUR: open=0.00, approved=2200.40, outstanding=2200.40, totalApproved=2200.40, totalSettled=0.00
		// PROPERTY USD: open=2345.67, approved=0.00, outstanding=2345.67, totalApproved=7250.50, totalSettled=7250.50
		mockMvc.perform(get("/api/management/liability-exposure")
						.param("groupBy", "claimType")
						.with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.breakdown", hasSize(4)))
				.andExpect(jsonPath("$.breakdown[0].group").value("MOTOR"))
				.andExpect(jsonPath("$.breakdown[0].currency").value("EUR"))
				.andExpect(jsonPath("$.breakdown[0].openEstimatedExposure").value("1500.10"))
				.andExpect(jsonPath("$.breakdown[0].outstandingExposure").value("1500.10"))
				.andExpect(jsonPath("$.breakdown[1].group").value("MOTOR"))
				.andExpect(jsonPath("$.breakdown[1].currency").value("USD"))
				.andExpect(jsonPath("$.breakdown[1].openEstimatedExposure").value("4691.34"))
				.andExpect(jsonPath("$.breakdown[1].approvedNotSettled").value("4100.25"))
				.andExpect(jsonPath("$.breakdown[1].outstandingExposure").value("8791.59"))
				.andExpect(jsonPath("$.breakdown[1].totalApprovedSettlement").value("4100.25"))
				.andExpect(jsonPath("$.breakdown[1].totalSettled").value("0.00"))
				.andExpect(jsonPath("$.breakdown[2].group").value("PROPERTY"))
				.andExpect(jsonPath("$.breakdown[2].currency").value("EUR"))
				.andExpect(jsonPath("$.breakdown[2].approvedNotSettled").value("2200.40"))
				.andExpect(jsonPath("$.breakdown[2].outstandingExposure").value("2200.40"))
				.andExpect(jsonPath("$.breakdown[3].group").value("PROPERTY"))
				.andExpect(jsonPath("$.breakdown[3].currency").value("USD"))
				.andExpect(jsonPath("$.breakdown[3].openEstimatedExposure").value("2345.67"))
				.andExpect(jsonPath("$.breakdown[3].approvedNotSettled").value("0.00"))
				.andExpect(jsonPath("$.breakdown[3].outstandingExposure").value("2345.67"))
				.andExpect(jsonPath("$.breakdown[3].totalApprovedSettlement").value("7250.50"))
				.andExpect(jsonPath("$.breakdown[3].totalSettled").value("7250.50"));

		// Optional filters market + claimType work cleanly
		mockMvc.perform(get("/api/management/liability-exposure")
						.param("market", "XA")
						.param("claimType", "MOTOR")
						.with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totals", hasSize(1)))
				.andExpect(jsonPath("$.totals[0].currency").value("USD"))
				.andExpect(jsonPath("$.totals[0].openEstimatedExposure").value("4691.34"))
				.andExpect(jsonPath("$.totals[0].approvedNotSettled").value("4100.25"))
				.andExpect(jsonPath("$.totals[0].outstandingExposure").value("8791.59"))
				.andExpect(jsonPath("$.totals[0].openClaimCount").value(2))
				.andExpect(jsonPath("$.totals[0].approvedNotSettledCount").value(1));

		// Invalid groupBy -> 400 VALIDATION_FAILED
		mockMvc.perform(get("/api/management/liability-exposure")
						.param("groupBy", "unknown")
						.with(bearer(managerToken)))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("groupBy")));

		// Dashboard liabilitySummary matches liability-exposure totals identically
		mockMvc.perform(get("/api/management/dashboard").with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.liabilitySummary", hasSize(2)))
				.andExpect(jsonPath("$.liabilitySummary[0].currency").value("EUR"))
				.andExpect(jsonPath("$.liabilitySummary[0].outstandingExposure").value("3700.50"))
				.andExpect(jsonPath("$.liabilitySummary[1].currency").value("USD"))
				.andExpect(jsonPath("$.liabilitySummary[1].outstandingExposure").value("11137.26"));
	}

	@Test
	void performanceMetricsComputeExactProcessingTimesDecisionMakersReleasesAndDateFilters() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officerAlpha = createUser("Alpha Officer", "alpha@example.test", "Password123!", UserRole.OFFICER);
		User officerBeta = createUser("Beta Officer", "beta@example.test", "Password123!", UserRole.OFFICER);
		User officerZero = createUser("Charlie Zero", "charlie@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String alphaToken = tokenFor(officerAlpha);
		String betaToken = tokenFor(officerBeta);
		String managerToken = tokenFor(manager);
		LocalDate incidentDate = LocalDate.now(clock).minusDays(5);

		// Claim 1: Alpha picks up then releases; Beta picks up, approves, settles.
		// Handling time for Beta's decision uses FIRST assigned_at (Alpha's pickup at 10:00Z) -> 24.0h; time to decision -> 34.0h
		ClaimDetailResponse claim1 = submitClaim(claimantToken, ClaimType.MOTOR, "XA", incidentDate, "Claim 1 released then decided.", "2000.00");
		mockMvc.perform(post("/api/claims/{id}/assign", claim1.id()).with(bearer(alphaToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/release", claim1.id())
						.with(bearer(alphaToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Releasing due to workload spike."))))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/assign", claim1.id()).with(bearer(betaToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", claim1.id())
						.with(bearer(betaToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "1800.00"))))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/settle", claim1.id()).with(bearer(betaToken))).andExpect(status().isOk());

		jdbcTemplate.update(
				"UPDATE claims SET created_at = ?, settled_at = ? WHERE id = ?",
				Timestamp.from(Instant.parse("2026-11-10T00:00:00Z")),
				Timestamp.from(Instant.parse("2026-11-11T15:00:00Z")),
				claim1.id()
		);
		jdbcTemplate.update(
				"UPDATE claim_assignments SET assigned_at = ?, released_at = ? WHERE claim_id = ? AND officer_id = ?",
				Timestamp.from(Instant.parse("2026-11-10T10:00:00Z")),
				Timestamp.from(Instant.parse("2026-11-10T12:00:00Z")),
				claim1.id(),
				officerAlpha.getId()
		);
		jdbcTemplate.update(
				"UPDATE claim_assignments SET assigned_at = ?, released_at = ? WHERE claim_id = ? AND officer_id = ?",
				Timestamp.from(Instant.parse("2026-11-10T14:00:00Z")),
				Timestamp.from(Instant.parse("2026-11-11T15:00:00Z")),
				claim1.id(),
				officerBeta.getId()
		);
		jdbcTemplate.update(
				"UPDATE claim_decisions SET decided_at = ? WHERE claim_id = ?",
				Timestamp.from(Instant.parse("2026-11-11T10:00:00Z")),
				claim1.id()
		);

		// Claim 2: Alpha picks up and rejects. Handling = 12.5h, timeToDecision = 18.5h
		ClaimDetailResponse claim2 = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", incidentDate, "Claim 2 rejected by alpha.", "3000.00");
		mockMvc.perform(post("/api/claims/{id}/assign", claim2.id()).with(bearer(alphaToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/reject", claim2.id())
						.with(bearer(alphaToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Insufficient proof of loss."))))
				.andExpect(status().isOk());
		jdbcTemplate.update(
				"UPDATE claims SET created_at = ? WHERE id = ?",
				Timestamp.from(Instant.parse("2026-11-12T00:00:00Z")),
				claim2.id()
		);
		jdbcTemplate.update(
				"UPDATE claim_assignments SET assigned_at = ? WHERE claim_id = ?",
				Timestamp.from(Instant.parse("2026-11-12T06:00:00Z")),
				claim2.id()
		);
		jdbcTemplate.update(
				"UPDATE claim_decisions SET decided_at = ? WHERE claim_id = ?",
				Timestamp.from(Instant.parse("2026-11-12T18:30:00Z")),
				claim2.id()
		);

		// Claim 3: Alpha picks up & requests info; Manager overrides and approves -> counted under Manager!
		// Handling = 12.0h, timeToDecision = 16.0h
		ClaimDetailResponse claim3 = submitClaim(claimantToken, ClaimType.MOTOR, "XA", incidentDate, "Claim 3 manager override.", "4000.00");
		mockMvc.perform(post("/api/claims/{id}/assign", claim3.id()).with(bearer(alphaToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/request-information", claim3.id())
						.with(bearer(alphaToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "Upload garage quote."))))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", claim3.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "3500.00"))))
				.andExpect(status().isOk());
		jdbcTemplate.update(
				"UPDATE claims SET created_at = ? WHERE id = ?",
				Timestamp.from(Instant.parse("2026-11-15T00:00:00Z")),
				claim3.id()
		);
		jdbcTemplate.update(
				"UPDATE claim_assignments SET assigned_at = ? WHERE claim_id = ?",
				Timestamp.from(Instant.parse("2026-11-15T04:00:00Z")),
				claim3.id()
		);
		jdbcTemplate.update(
				"UPDATE claim_decisions SET decided_at = ? WHERE claim_id = ?",
				Timestamp.from(Instant.parse("2026-11-15T16:00:00Z")),
				claim3.id()
		);

		// Claim 4 (later date: Nov 25-26): Alpha picks up, approves, settles. Handling = 6.0h, timeToDecision = 8.0h
		ClaimDetailResponse claim4 = submitClaim(claimantToken, ClaimType.MOTOR, "XA", incidentDate, "Claim 4 later window.", "1500.00");
		mockMvc.perform(post("/api/claims/{id}/assign", claim4.id()).with(bearer(alphaToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", claim4.id())
						.with(bearer(alphaToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "1400.00"))))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/settle", claim4.id()).with(bearer(alphaToken))).andExpect(status().isOk());
		jdbcTemplate.update(
				"UPDATE claims SET created_at = ?, settled_at = ? WHERE id = ?",
				Timestamp.from(Instant.parse("2026-11-25T00:00:00Z")),
				Timestamp.from(Instant.parse("2026-11-26T08:00:00Z")),
				claim4.id()
		);
		jdbcTemplate.update(
				"UPDATE claim_assignments SET assigned_at = ? WHERE claim_id = ?",
				Timestamp.from(Instant.parse("2026-11-25T02:00:00Z")),
				claim4.id()
		);
		jdbcTemplate.update(
				"UPDATE claim_decisions SET decided_at = ? WHERE claim_id = ?",
				Timestamp.from(Instant.parse("2026-11-25T08:00:00Z")),
				claim4.id()
		);

		// AC 4 & AC 7: Unfiltered performance (all time) accessible by both MANAGER and OFFICER
		for (String token : new String[] { managerToken, alphaToken }) {
			mockMvc.perform(get("/api/management/performance").with(bearer(token)))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.generatedAt").isNotEmpty())
					.andExpect(jsonPath("$.from").value(nullValue()))
					.andExpect(jsonPath("$.to").value(nullValue()))
					.andExpect(jsonPath("$.people", hasSize(4)))
					// 0: Alpha Officer -> 2 processed (1 app, 1 rej), 1 settled, 1 release, avgHandling=(12.5+6)/2=9.3, avgTTD=(18.5+8)/2=13.3
					.andExpect(jsonPath("$.people[0].userId").value(officerAlpha.getId()))
					.andExpect(jsonPath("$.people[0].name").value("Alpha Officer"))
					.andExpect(jsonPath("$.people[0].role").value("OFFICER"))
					.andExpect(jsonPath("$.people[0].processed").value(2))
					.andExpect(jsonPath("$.people[0].approvals").value(1))
					.andExpect(jsonPath("$.people[0].rejections").value(1))
					.andExpect(jsonPath("$.people[0].settled").value(1))
					.andExpect(jsonPath("$.people[0].releases").value(1))
					.andExpect(jsonPath("$.people[0].avgHandlingHours").value(9.3))
					.andExpect(jsonPath("$.people[0].avgTimeToDecisionHours").value(13.3))
					// 1: Beta Officer -> 1 processed (1 app, 0 rej), 1 settled, 0 releases, avgHandling=24.0, avgTTD=34.0
					.andExpect(jsonPath("$.people[1].userId").value(officerBeta.getId()))
					.andExpect(jsonPath("$.people[1].processed").value(1))
					.andExpect(jsonPath("$.people[1].approvals").value(1))
					.andExpect(jsonPath("$.people[1].rejections").value(0))
					.andExpect(jsonPath("$.people[1].settled").value(1))
					.andExpect(jsonPath("$.people[1].releases").value(0))
					.andExpect(jsonPath("$.people[1].avgHandlingHours").value(24.0))
					.andExpect(jsonPath("$.people[1].avgTimeToDecisionHours").value(34.0))
					// 2: Charlie Zero -> 0 decisions -> processing times MUST be null
					.andExpect(jsonPath("$.people[2].userId").value(officerZero.getId()))
					.andExpect(jsonPath("$.people[2].processed").value(0))
					.andExpect(jsonPath("$.people[2].approvals").value(0))
					.andExpect(jsonPath("$.people[2].rejections").value(0))
					.andExpect(jsonPath("$.people[2].settled").value(0))
					.andExpect(jsonPath("$.people[2].releases").value(0))
					.andExpect(jsonPath("$.people[2].avgHandlingHours").value(nullValue()))
					.andExpect(jsonPath("$.people[2].avgTimeToDecisionHours").value(nullValue()))
					// 3: Manager One -> manager override decision counted under actual decision maker
					.andExpect(jsonPath("$.people[3].userId").value(manager.getId()))
					.andExpect(jsonPath("$.people[3].role").value("MANAGER"))
					.andExpect(jsonPath("$.people[3].processed").value(1))
					.andExpect(jsonPath("$.people[3].approvals").value(1))
					.andExpect(jsonPath("$.people[3].rejections").value(0))
					.andExpect(jsonPath("$.people[3].settled").value(0))
					.andExpect(jsonPath("$.people[3].releases").value(0))
					.andExpect(jsonPath("$.people[3].avgHandlingHours").value(12.0))
					.andExpect(jsonPath("$.people[3].avgTimeToDecisionHours").value(16.0))
					// Team summary: 4 processed (3 app, 1 rej), 2 settled, avgHandling=54.5/4=13.6, avgTTD=76.5/4=19.1
					.andExpect(jsonPath("$.team.processed").value(4))
					.andExpect(jsonPath("$.team.approvals").value(3))
					.andExpect(jsonPath("$.team.rejections").value(1))
					.andExpect(jsonPath("$.team.settled").value(2))
					.andExpect(jsonPath("$.team.avgHandlingHours").value(13.6))
					.andExpect(jsonPath("$.team.avgTimeToDecisionHours").value(19.1));
		}

		// AC 5: Date range [2026-11-10, 2026-11-15] excludes Claim 4 (Nov 25-26)
		mockMvc.perform(get("/api/management/performance")
						.param("from", "2026-11-10")
						.param("to", "2026-11-15")
						.with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.from").value("2026-11-10"))
				.andExpect(jsonPath("$.to").value("2026-11-15"))
				.andExpect(jsonPath("$.people[0].processed").value(1))
				.andExpect(jsonPath("$.people[0].approvals").value(0))
				.andExpect(jsonPath("$.people[0].rejections").value(1))
				.andExpect(jsonPath("$.people[0].settled").value(0))
				.andExpect(jsonPath("$.people[0].releases").value(1))
				.andExpect(jsonPath("$.people[0].avgHandlingHours").value(12.5))
				.andExpect(jsonPath("$.people[0].avgTimeToDecisionHours").value(18.5))
				.andExpect(jsonPath("$.team.processed").value(3))
				.andExpect(jsonPath("$.team.approvals").value(2))
				.andExpect(jsonPath("$.team.rejections").value(1))
				.andExpect(jsonPath("$.team.settled").value(1))
				.andExpect(jsonPath("$.team.avgHandlingHours").value(16.2))
				.andExpect(jsonPath("$.team.avgTimeToDecisionHours").value(22.8));

		// AC 6: Date range with no decisions -> processing times are null (never 0 or NaN)
		mockMvc.perform(get("/api/management/performance")
						.param("from", "2026-01-01")
						.param("to", "2026-01-31")
						.with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.team.processed").value(0))
				.andExpect(jsonPath("$.team.approvals").value(0))
				.andExpect(jsonPath("$.team.rejections").value(0))
				.andExpect(jsonPath("$.team.settled").value(0))
				.andExpect(jsonPath("$.team.avgHandlingHours").value(nullValue()))
				.andExpect(jsonPath("$.team.avgTimeToDecisionHours").value(nullValue()))
				.andExpect(jsonPath("$.people[0].processed").value(0))
				.andExpect(jsonPath("$.people[0].avgHandlingHours").value(nullValue()))
				.andExpect(jsonPath("$.people[0].avgTimeToDecisionHours").value(nullValue()));

		// Edge case (§9): from after to -> 400 VALIDATION_FAILED
		mockMvc.perform(get("/api/management/performance")
						.param("from", "2026-11-20")
						.param("to", "2026-11-10")
						.with(bearer(managerToken)))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("from")));
	}

	@Test
	void roleAccessEnforcedForPerformanceAndLiabilityExposure() throws Exception {
		User claimant = createUser("Claimant", "c@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer", "o@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager", "m@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String officerToken = tokenFor(officer);
		String managerToken = tokenFor(manager);

		// Manager -> 200 on both
		mockMvc.perform(get("/api/management/performance").with(bearer(managerToken)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/management/liability-exposure").with(bearer(managerToken)))
				.andExpect(status().isOk());

		// AC 7: Officer -> 200 on performance, 403 on liability-exposure (OQ-04)
		mockMvc.perform(get("/api/management/performance").with(bearer(officerToken)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/management/liability-exposure").with(bearer(officerToken)))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// AC 7: Claimant -> 403 on both
		mockMvc.perform(get("/api/management/performance").with(bearer(claimantToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		mockMvc.perform(get("/api/management/liability-exposure").with(bearer(claimantToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// Unauthenticated -> 401 on both
		mockMvc.perform(get("/api/management/performance"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		mockMvc.perform(get("/api/management/liability-exposure"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}
}
