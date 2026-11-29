package com.claimsplatform.management.api;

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

class ManagementDashboardIT extends AbstractIntegrationTest {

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
	void emptyDatabaseReturnsZeroCountsNullOldestPendingAndEmptyLiabilitySummary() throws Exception {
		User manager = createUser("Manager One", "manager@example.test", "Password123!", UserRole.MANAGER);
		User officerIdle = createUser("Officer Idle", "idle@example.test", "Password123!", UserRole.OFFICER);
		createInactiveUser("Officer Former", "former@example.test", "Password123!", UserRole.OFFICER);

		String managerToken = tokenFor(manager);
		String officerToken = tokenFor(officerIdle);

		// AC 5: empty claims -> all status & type counts 0, oldestPendingSubmittedAt null, liabilitySummary []
		mockMvc.perform(get("/api/management/dashboard").with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.generatedAt").isNotEmpty())
				.andExpect(jsonPath("$.countsByStatus.PENDING_ASSIGNMENT").value(0))
				.andExpect(jsonPath("$.countsByStatus.UNDER_REVIEW").value(0))
				.andExpect(jsonPath("$.countsByStatus.INFORMATION_REQUESTED").value(0))
				.andExpect(jsonPath("$.countsByStatus.APPROVED").value(0))
				.andExpect(jsonPath("$.countsByStatus.REJECTED").value(0))
				.andExpect(jsonPath("$.countsByStatus.SETTLED").value(0))
				.andExpect(jsonPath("$.countsByStatus.WITHDRAWN").value(0))
				.andExpect(jsonPath("$.openClaims").value(0))
				.andExpect(jsonPath("$.oldestPendingSubmittedAt").value(nullValue()))
				.andExpect(jsonPath("$.countsByType.MOTOR").value(0))
				.andExpect(jsonPath("$.countsByType.PROPERTY").value(0))
				.andExpect(jsonPath("$.liabilitySummary", hasSize(0)));

		// AC 2 & AC 3: active officer with 0 claims appears; inactive officer excluded; officer can read workload
		mockMvc.perform(get("/api/management/workload").with(bearer(officerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.generatedAt").isNotEmpty())
				.andExpect(jsonPath("$.pendingAssignment").value(0))
				.andExpect(jsonPath("$.officers", hasSize(1)))
				.andExpect(jsonPath("$.officers[0].officerId").value(officerIdle.getId()))
				.andExpect(jsonPath("$.officers[0].officerName").value("Officer Idle"))
				.andExpect(jsonPath("$.officers[0].underReview").value(0))
				.andExpect(jsonPath("$.officers[0].informationRequested").value(0))
				.andExpect(jsonPath("$.officers[0].approvedAwaitingSettlement").value(0))
				.andExpect(jsonPath("$.officers[0].totalActive").value(0));
	}

	@Test
	void populatedDatasetMatchesExactDatabaseAggregatesAcrossAllStatusesAndOfficers() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officerAlpha = createUser("Alpha Officer", "alpha@example.test", "Password123!", UserRole.OFFICER);
		User officerBeta = createUser("Beta Officer", "beta@example.test", "Password123!", UserRole.OFFICER);
		User officerZero = createUser("Charlie Zero", "charlie@example.test", "Password123!", UserRole.OFFICER);
		User officerDeactivated = createUser("Deactivated Officer", "deactivated@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String alphaToken = tokenFor(officerAlpha);
		String betaToken = tokenFor(officerBeta);
		String deactivatedToken = tokenFor(officerDeactivated);
		String managerToken = tokenFor(manager);
		LocalDate incidentDate = LocalDate.now(clock).minusDays(5);

		// 1-2. Two PENDING_ASSIGNMENT claims (XA:USD MOTOR 1000.25, XB:EUR PROPERTY 2500.50) with controlled timestamps
		ClaimDetailResponse pendingOlder = submitClaim(claimantToken, ClaimType.MOTOR, "XA", incidentDate, "Pending older motor claim.", "1000.25");
		ClaimDetailResponse pendingNewer = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", incidentDate, "Pending newer property claim.", "2500.50");
		Instant olderPendingAt = Instant.parse("2026-11-20T01:00:00Z");
		Instant newerPendingAt = Instant.parse("2026-11-25T10:30:00Z");
		jdbcTemplate.update("UPDATE claims SET created_at = ? WHERE id = ?", Timestamp.from(olderPendingAt), pendingOlder.id());
		jdbcTemplate.update("UPDATE claims SET created_at = ? WHERE id = ?", Timestamp.from(newerPendingAt), pendingNewer.id());

		// 3-4. Two UNDER_REVIEW claims: one on Alpha (XA:USD MOTOR 3000.00), one on Deactivated officer (XB:EUR MOTOR 1500.00)
		ClaimDetailResponse underReviewAlpha = submitClaim(claimantToken, ClaimType.MOTOR, "XA", incidentDate, "Under review by alpha.", "3000.00");
		mockMvc.perform(post("/api/claims/{id}/assign", underReviewAlpha.id()).with(bearer(alphaToken)))
				.andExpect(status().isOk());

		ClaimDetailResponse underReviewDeactivated = submitClaim(claimantToken, ClaimType.MOTOR, "XB", incidentDate, "Under review by soon-deactivated officer.", "1500.00");
		mockMvc.perform(post("/api/claims/{id}/assign", underReviewDeactivated.id()).with(bearer(deactivatedToken)))
				.andExpect(status().isOk());
		jdbcTemplate.update("UPDATE users SET active = FALSE WHERE id = ?", officerDeactivated.getId());

		// 5. One INFORMATION_REQUESTED claim on Alpha (XA:USD PROPERTY 2000.75)
		ClaimDetailResponse infoReqAlpha = submitClaim(claimantToken, ClaimType.PROPERTY, "XA", incidentDate, "Info requested by alpha.", "2000.75");
		mockMvc.perform(post("/api/claims/{id}/assign", infoReqAlpha.id()).with(bearer(alphaToken)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/request-information", infoReqAlpha.id())
						.with(bearer(alphaToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "Please attach repair invoice."))))
				.andExpect(status().isOk());

		// 6-7. Two APPROVED claims: Alpha (XA:USD MOTOR est 5000.00, approved 4200.10), Beta (XB:EUR PROPERTY est 3500.00, approved 3100.40)
		ClaimDetailResponse approvedAlpha = submitClaim(claimantToken, ClaimType.MOTOR, "XA", incidentDate, "Approved by alpha.", "5000.00");
		mockMvc.perform(post("/api/claims/{id}/assign", approvedAlpha.id()).with(bearer(alphaToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", approvedAlpha.id())
						.with(bearer(alphaToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "4200.10"))))
				.andExpect(status().isOk());

		ClaimDetailResponse approvedBeta = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", incidentDate, "Approved by beta.", "3500.00");
		mockMvc.perform(post("/api/claims/{id}/assign", approvedBeta.id()).with(bearer(betaToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", approvedBeta.id())
						.with(bearer(betaToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "3100.40"))))
				.andExpect(status().isOk());

		// 8. One REJECTED claim on Beta (XA:USD MOTOR est 9000.00 -> must NOT add to active workload or exposure)
		ClaimDetailResponse rejectedBeta = submitClaim(claimantToken, ClaimType.MOTOR, "XA", incidentDate, "Rejected by beta.", "9000.00");
		mockMvc.perform(post("/api/claims/{id}/assign", rejectedBeta.id()).with(bearer(betaToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/reject", rejectedBeta.id())
						.with(bearer(betaToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Incident outside policy coverage period."))))
				.andExpect(status().isOk());

		// 9. One SETTLED claim on Beta (XB:EUR PROPERTY est 7000.00, settled 6500.00 -> must NOT add to active workload or outstanding exposure)
		ClaimDetailResponse settledBeta = submitClaim(claimantToken, ClaimType.PROPERTY, "XB", incidentDate, "Settled by beta.", "7000.00");
		mockMvc.perform(post("/api/claims/{id}/assign", settledBeta.id()).with(bearer(betaToken))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/approve", settledBeta.id())
						.with(bearer(betaToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "6500.00"))))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/settle", settledBeta.id()).with(bearer(betaToken))).andExpect(status().isOk());

		// 10. One WITHDRAWN claim (XA:USD MOTOR est 8000.00 -> must NOT add to exposure)
		ClaimDetailResponse withdrawn = submitClaim(claimantToken, ClaimType.MOTOR, "XA", incidentDate, "Withdrawn by claimant.", "8000.00");
		mockMvc.perform(post("/api/claims/{id}/withdraw", withdrawn.id())
						.with(bearer(claimantToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Resolved directly with third party."))))
				.andExpect(status().isOk());

		// Expected totals:
		// Status counts: PENDING=2, UNDER_REVIEW=2 (incl. deactivated officer's claim), INFO_REQ=1, APPROVED=2, REJECTED=1, SETTLED=1, WITHDRAWN=1
		// openClaims = 2 + 2 + 1 + 2 = 7
		// Type counts: MOTOR = 6 (pendingOlder, underReviewAlpha, underReviewDeactivated, approvedAlpha, rejectedBeta, withdrawn),
		//              PROPERTY = 4 (pendingNewer, infoReqAlpha, approvedBeta, settledBeta)
		// Outstanding exposure:
		//   EUR: openEstimated (2500.50 + 1500.00 = 4000.50) + approvedNotSettled (3100.40) = 7100.90
		//   USD: openEstimated (1000.25 + 3000.00 + 2000.75 = 6001.00) + approvedNotSettled (4200.10) = 10201.10
		mockMvc.perform(get("/api/management/dashboard").with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.generatedAt").isNotEmpty())
				.andExpect(jsonPath("$.countsByStatus.PENDING_ASSIGNMENT").value(2))
				.andExpect(jsonPath("$.countsByStatus.UNDER_REVIEW").value(2))
				.andExpect(jsonPath("$.countsByStatus.INFORMATION_REQUESTED").value(1))
				.andExpect(jsonPath("$.countsByStatus.APPROVED").value(2))
				.andExpect(jsonPath("$.countsByStatus.REJECTED").value(1))
				.andExpect(jsonPath("$.countsByStatus.SETTLED").value(1))
				.andExpect(jsonPath("$.countsByStatus.WITHDRAWN").value(1))
				.andExpect(jsonPath("$.openClaims").value(7))
				.andExpect(jsonPath("$.oldestPendingSubmittedAt").value("2026-11-20T01:00:00Z"))
				.andExpect(jsonPath("$.countsByType.MOTOR").value(6))
				.andExpect(jsonPath("$.countsByType.PROPERTY").value(4))
				.andExpect(jsonPath("$.liabilitySummary", hasSize(2)))
				.andExpect(jsonPath("$.liabilitySummary[0].currency").value("EUR"))
				.andExpect(jsonPath("$.liabilitySummary[0].outstandingExposure").value("7100.90"))
				.andExpect(jsonPath("$.liabilitySummary[1].currency").value("USD"))
				.andExpect(jsonPath("$.liabilitySummary[1].outstandingExposure").value("10201.10"));

		// Workload: pendingAssignment=2, 3 active officers (Deactivated excluded):
		// Alpha Officer: underReview=1, informationRequested=1, approvedAwaitingSettlement=1, totalActive=3
		// Beta Officer: underReview=0, informationRequested=0, approvedAwaitingSettlement=1, totalActive=1 (rejected & settled excluded)
		// Charlie Zero: 0, 0, 0, totalActive=0
		for (String token : new String[] { managerToken, alphaToken }) {
			mockMvc.perform(get("/api/management/workload").with(bearer(token)))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.generatedAt").isNotEmpty())
					.andExpect(jsonPath("$.pendingAssignment").value(2))
					.andExpect(jsonPath("$.officers", hasSize(3)))
					.andExpect(jsonPath("$.officers[0].officerId").value(officerAlpha.getId()))
					.andExpect(jsonPath("$.officers[0].officerName").value("Alpha Officer"))
					.andExpect(jsonPath("$.officers[0].underReview").value(1))
					.andExpect(jsonPath("$.officers[0].informationRequested").value(1))
					.andExpect(jsonPath("$.officers[0].approvedAwaitingSettlement").value(1))
					.andExpect(jsonPath("$.officers[0].totalActive").value(3))
					.andExpect(jsonPath("$.officers[1].officerId").value(officerBeta.getId()))
					.andExpect(jsonPath("$.officers[1].officerName").value("Beta Officer"))
					.andExpect(jsonPath("$.officers[1].underReview").value(0))
					.andExpect(jsonPath("$.officers[1].informationRequested").value(0))
					.andExpect(jsonPath("$.officers[1].approvedAwaitingSettlement").value(1))
					.andExpect(jsonPath("$.officers[1].totalActive").value(1))
					.andExpect(jsonPath("$.officers[2].officerId").value(officerZero.getId()))
					.andExpect(jsonPath("$.officers[2].officerName").value("Charlie Zero"))
					.andExpect(jsonPath("$.officers[2].underReview").value(0))
					.andExpect(jsonPath("$.officers[2].informationRequested").value(0))
					.andExpect(jsonPath("$.officers[2].approvedAwaitingSettlement").value(0))
					.andExpect(jsonPath("$.officers[2].totalActive").value(0));
		}
	}

	@Test
	void roleAccessEnforcedForDashboardAndWorkload() throws Exception {
		User claimant = createUser("Claimant", "c@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer", "o@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager", "m@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String officerToken = tokenFor(officer);
		String managerToken = tokenFor(manager);

		// Manager -> 200 on both
		mockMvc.perform(get("/api/management/dashboard").with(bearer(managerToken)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/management/workload").with(bearer(managerToken)))
				.andExpect(status().isOk());

		// Officer -> 200 on workload, 403 on dashboard (AC 3, OQ-04)
		mockMvc.perform(get("/api/management/workload").with(bearer(officerToken)))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/management/dashboard").with(bearer(officerToken)))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// Claimant -> 403 on both (AC 4)
		mockMvc.perform(get("/api/management/dashboard").with(bearer(claimantToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		mockMvc.perform(get("/api/management/workload").with(bearer(claimantToken)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// Unauthenticated -> 401 on both
		mockMvc.perform(get("/api/management/dashboard"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		mockMvc.perform(get("/api/management/workload"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}
}
