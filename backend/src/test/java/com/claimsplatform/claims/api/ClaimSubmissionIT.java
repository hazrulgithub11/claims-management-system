package com.claimsplatform.claims.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

class ClaimSubmissionIT extends AbstractIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private ClaimRepository claimRepository;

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
	void getMarketsConfigReturnsConfiguredMarketsForAnyAuthenticatedRoleAndRejectsUnauthenticated() throws Exception {
		mockMvc.perform(get("/api/config/markets"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

		User claimant = createUser("Claimant One", "claimant1@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);

		for (User user : List.of(claimant, officer)) {
			mockMvc.perform(get("/api/config/markets").with(bearer(tokenFor(user))))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.length()").value(3))
					.andExpect(jsonPath("$[0].code").value("XA"))
					.andExpect(jsonPath("$[0].currency").value("USD"))
					.andExpect(jsonPath("$[1].code").value("XB"))
					.andExpect(jsonPath("$[1].currency").value("EUR"))
					.andExpect(jsonPath("$[2].code").value("XC"))
					.andExpect(jsonPath("$[2].currency").value("GBP"));
		}
	}

	@Test
	void ac1ClaimantSubmitsValidClaimCreatesPendingClaimWithDerivedCurrencyAndAuditRow() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		String token = tokenFor(claimant);
		LocalDate incidentDate = LocalDate.now(clock).minusDays(2);

		String body = jsonMapper.writeValueAsString(Map.of(
				"claimType", "MOTOR",
				"market", "XB",
				"incidentDate", incidentDate.toString(),
				"incidentDescription", "Rear-ended at traffic lights; bumper and boot damaged.",
				"estimatedLoss", "4500.5"
		));

		MvcResult result = mockMvc.perform(post("/api/claims")
						.with(bearer(token))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.claimReference").value(matchesPattern("CLM-\\d{4}-\\d{6}")))
				.andExpect(jsonPath("$.claimType").value("MOTOR"))
				.andExpect(jsonPath("$.market").value("XB"))
				.andExpect(jsonPath("$.currency").value("EUR"))
				.andExpect(jsonPath("$.status").value("PENDING_ASSIGNMENT"))
				.andExpect(jsonPath("$.incidentDate").value(incidentDate.toString()))
				.andExpect(jsonPath("$.incidentDescription").value("Rear-ended at traffic lights; bumper and boot damaged."))
				.andExpect(jsonPath("$.estimatedLoss").value("4500.50"))
				.andExpect(jsonPath("$.settlementAmount").value(nullValue()))
				.andExpect(jsonPath("$.claimant.id").value(claimant.getId()))
				.andExpect(jsonPath("$.claimant.name").value("Aisha Rahman"))
				.andExpect(jsonPath("$.currentOfficer").value(nullValue()))
				.andExpect(jsonPath("$.openInformationRequest").value(nullValue()))
				.andExpect(jsonPath("$.allowedActions", containsInAnyOrder("WITHDRAW", "UPLOAD_DOCUMENT")))
				.andReturn();

		ClaimDetailResponse created = jsonMapper.readValue(
				result.getResponse().getContentAsString(),
				ClaimDetailResponse.class
		);
		assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
				.isEqualTo("/api/claims/" + created.id());

		List<AuditLog> audits = auditService.findForClaim(created.id());
		assertThat(audits).hasSize(1);
		AuditLog audit = audits.getFirst();
		assertThat(audit.getAction()).isEqualTo(AuditAction.CLAIM_SUBMITTED.name());
		assertThat(audit.getActorId()).isEqualTo(claimant.getId());
		assertThat(audit.getActorRole()).isEqualTo("CLAIMANT");
		assertThat(audit.getDetails())
				.containsEntry("toStatus", "PENDING_ASSIGNMENT")
				.containsEntry("claimType", "MOTOR")
				.containsEntry("estimatedLoss", "4500.50");
	}

	@Test
	void ac2FutureIncidentDateReturns400ValidationFailedOnIncidentDate() throws Exception {
		User claimant = createUser("Claimant", "claimant@example.test", "Password123!", UserRole.CLAIMANT);
		LocalDate tomorrow = LocalDate.now(clock).plusDays(1);

		String body = jsonMapper.writeValueAsString(Map.of(
				"claimType", "PROPERTY",
				"market", "XA",
				"incidentDate", tomorrow.toString(),
				"incidentDescription", "Roof leak during heavy storm causing ceiling damage.",
				"estimatedLoss", "1200.00"
		));

		mockMvc.perform(post("/api/claims")
						.with(bearer(tokenFor(claimant)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("incidentDate")));

		assertThat(claimRepository.count()).isZero();
	}

	@Test
	void ac3UnconfiguredMarketAndInvalidPayloadReturn400ValidationFailed() throws Exception {
		User claimant = createUser("Claimant", "claimant@example.test", "Password123!", UserRole.CLAIMANT);
		LocalDate today = LocalDate.now(clock);

		String unknownMarketBody = jsonMapper.writeValueAsString(Map.of(
				"claimType", "MOTOR",
				"market", "ZZ",
				"incidentDate", today.toString(),
				"incidentDescription", "Side mirror clipped while parked on street.",
				"estimatedLoss", "650.00"
		));

		mockMvc.perform(post("/api/claims")
						.with(bearer(tokenFor(claimant)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(unknownMarketBody))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("market")));

		String invalidAmountAndDescription = jsonMapper.writeValueAsString(Map.of(
				"claimType", "MOTOR",
				"market", "XA",
				"incidentDate", today.toString(),
				"incidentDescription", "Short",
				"estimatedLoss", "0.00"
		));

		mockMvc.perform(post("/api/claims")
						.with(bearer(tokenFor(claimant)))
						.contentType(MediaType.APPLICATION_JSON)
						.content(invalidAmountAndDescription))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("incidentDescription")))
				.andExpect(jsonPath("$.errors[*].field", hasItem("estimatedLoss")));

		assertThat(claimRepository.count()).isZero();
	}

	@Test
	void ac4OfficerAndManagerCannotSubmitClaimsAndReceive403() throws Exception {
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager1@example.test", "Password123!", UserRole.MANAGER);
		String body = jsonMapper.writeValueAsString(Map.of(
				"claimType", "MOTOR",
				"market", "XA",
				"incidentDate", LocalDate.now(clock).minusDays(1).toString(),
				"incidentDescription", "Front windshield cracked by stone on highway.",
				"estimatedLoss", "900.00"
		));

		for (User staff : List.of(officer, manager)) {
			mockMvc.perform(post("/api/claims")
							.with(bearer(tokenFor(staff)))
							.contentType(MediaType.APPLICATION_JSON)
							.content(body))
					.andExpect(status().isForbidden())
					.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}

		assertThat(claimRepository.count()).isZero();
	}
}
