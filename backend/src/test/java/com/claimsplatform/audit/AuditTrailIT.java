package com.claimsplatform.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.auth.api.dto.UserResponse;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.documents.api.dto.DocumentResponse;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

/**
 * Mandatory Test #11 (code-standards.md §8.2, feature-specs/audit-log.md AC 1–5):
 * Verifies every single audit action in §3 is recorded accurately, failed actions write zero audit rows,
 * and {@code GET /api/claims/{id}/timeline} enforces role scoping and OQ-10 claimant masking.
 */
class AuditTrailIT extends AbstractIntegrationTest {

	@TempDir
	static Path tempStorageDir;

	@DynamicPropertySource
	static void configureStorageDir(DynamicPropertyRegistry registry) {
		registry.add("app.storage.dir", () -> tempStorageDir.toAbsolutePath().toString());
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private AuditService auditService;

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
	void allTwelveAuditActionsAreRecordedWithAccurateActorsAndDetailsAndFailedActionsWriteNoRows() throws Exception {
		// 1. USER_REGISTERED (entity_type = USER)
		UserResponse registeredClaimant = registerClaimant("Aisha Rahman", "aisha@example.test", "StrongPass123!");
		String claimantToken = loginAndGetToken("aisha@example.test", "StrongPass123!");

		User otherClaimant = createUser("Other Claimant", "other@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer Alpha", "alpha@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer Beta", "beta@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager@example.test", "Password123!", UserRole.MANAGER);

		String otherClaimantToken = tokenFor(otherClaimant);
		String tokenA = tokenFor(officerA);
		String tokenB = tokenFor(officerB);
		String managerToken = tokenFor(manager);
		LocalDate incidentDate = LocalDate.now(clock).minusDays(3);

		List<AuditLog> userAudits = auditService.findForEntity(AuditEntityType.USER, registeredClaimant.id());
		assertThat(userAudits).hasSize(1);
		assertThat(userAudits.getFirst().getAction()).isEqualTo(AuditAction.USER_REGISTERED.name());
		assertThat(userAudits.getFirst().getActorId()).isEqualTo(registeredClaimant.id());
		assertThat(userAudits.getFirst().getActorRole()).isEqualTo("CLAIMANT");
		assertThat(userAudits.getFirst().getCreatedAt()).isNotNull();
		assertThat(userAudits.getFirst().getDetails()).containsEntry("email", "aisha@example.test");

		// === Flow 1: full lifecycle covering SUBMIT, UPLOAD, ASSIGN, RELEASE, ASSIGN, REASSIGN, INFO_REQ, INFO_PROV, APPROVE, SETTLE ===
		// 2. CLAIM_SUBMITTED
		ClaimDetailResponse claim1 = submitClaim(
				claimantToken,
				ClaimType.MOTOR,
				"XA",
				incidentDate,
				"Rear-end collision at downtown intersection.",
				"4500.00"
		);

		// 3. DOCUMENT_UPLOADED
		MockMultipartFile pdf = new MockMultipartFile(
				"file",
				"police-report.pdf",
				"application/pdf",
				"%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.US_ASCII)
		);
		MvcResult uploadResult = mockMvc.perform(multipart("/api/claims/{id}/documents", claim1.id())
						.file(pdf)
						.with(bearer(claimantToken)))
				.andExpect(status().isCreated())
				.andReturn();
		DocumentResponse uploadedDoc = jsonMapper.readValue(
				uploadResult.getResponse().getContentAsString(),
				DocumentResponse.class
		);

		// 4. CLAIM_ASSIGNED (Officer A picks up)
		mockMvc.perform(post("/api/claims/{id}/assign", claim1.id()).with(bearer(tokenA)))
				.andExpect(status().isOk());

		// 5. CLAIM_RELEASED (Officer A releases with confidential internal reason)
		String internalReleaseReason = "Officer Alpha stepping out for urgent medical leave.";
		mockMvc.perform(post("/api/claims/{id}/release", claim1.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", internalReleaseReason))))
				.andExpect(status().isOk());

		// Officer A picks up again so Manager can reassign to Officer B
		mockMvc.perform(post("/api/claims/{id}/assign", claim1.id()).with(bearer(tokenA)))
				.andExpect(status().isOk());

		// 6. CLAIM_REASSIGNED (Manager reassigns A -> B with internal reason)
		String internalReassignReason = "Rebalancing high-value motor claims to senior team.";
		mockMvc.perform(post("/api/claims/{id}/reassign", claim1.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"officerId", officerB.getId(),
								"reason", internalReassignReason
						))))
				.andExpect(status().isOk());

		// 7. INFORMATION_REQUESTED (Officer B requests info)
		String infoRequestMsg = "Please provide the garage repair estimate breakdown.";
		mockMvc.perform(post("/api/claims/{id}/request-information", claim1.id())
						.with(bearer(tokenB))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", infoRequestMsg))))
				.andExpect(status().isOk());

		// 8. INFORMATION_PROVIDED (Claimant responds linking uploaded document)
		mockMvc.perform(post("/api/claims/{id}/respond-information", claim1.id())
						.with(bearer(claimantToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"message", "Attached the full garage estimate and police report.",
								"documentIds", List.of(uploadedDoc.id())
						))))
				.andExpect(status().isOk());

		// AC 2: Failed actions (403, 409, 400) must NOT write any audit rows!
		int auditCountBeforeFailures = auditService.findForClaim(claim1.id()).size();
		// 403: Officer A tries to approve claim now assigned to Officer B
		mockMvc.perform(post("/api/claims/{id}/approve", claim1.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "4000.00"))))
				.andExpect(status().isForbidden());
		// 409: Officer B tries to settle before approval
		mockMvc.perform(post("/api/claims/{id}/settle", claim1.id()).with(bearer(tokenB)))
				.andExpect(status().isConflict());
		// 400: Officer B tries to approve with negative settlementAmount
		mockMvc.perform(post("/api/claims/{id}/approve", claim1.id())
						.with(bearer(tokenB))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("settlementAmount", "-10.00"))))
				.andExpect(status().isBadRequest());
		assertThat(auditService.findForClaim(claim1.id())).hasSize(auditCountBeforeFailures);

		// 9. CLAIM_APPROVED (Manager approves with note)
		String approvalNote = "Verified repair invoice and police report.";
		mockMvc.perform(post("/api/claims/{id}/approve", claim1.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"settlementAmount", "4150.00",
								"note", approvalNote
						))))
				.andExpect(status().isOk());

		// 10. CLAIM_SETTLED (Officer B settles with note)
		String settleNote = "Bank transfer ref PAY-2026-0091";
		mockMvc.perform(post("/api/claims/{id}/settle", claim1.id())
						.with(bearer(tokenB))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("note", settleNote))))
				.andExpect(status().isOk());

		// === Flow 2: CLAIM_WITHDRAWN ===
		ClaimDetailResponse claim2 = submitClaim(
				claimantToken,
				ClaimType.PROPERTY,
				"XB",
				incidentDate,
				"Minor fence damage during windstorm.",
				"800.00"
		);
		String withdrawalReason = "Covered the repair privately below deductible.";
		mockMvc.perform(post("/api/claims/{id}/withdraw", claim2.id())
						.with(bearer(claimantToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", withdrawalReason))))
				.andExpect(status().isOk());

		// === Flow 3: CLAIM_REJECTED (Manager override from INFORMATION_REQUESTED) ===
		ClaimDetailResponse claim3 = submitClaim(
				claimantToken,
				ClaimType.MOTOR,
				"XA",
				incidentDate,
				"Windshield crack on highway.",
				"1200.00"
		);
		mockMvc.perform(post("/api/claims/{id}/assign", claim3.id()).with(bearer(tokenA))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/request-information", claim3.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "Upload windshield photo."))))
				.andExpect(status().isOk());
		String rejectionReason = "Policy does not include glass coverage rider.";
		mockMvc.perform(post("/api/claims/{id}/reject", claim3.id())
						.with(bearer(managerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", rejectionReason))))
				.andExpect(status().isOk());

		// Verify EVERY SINGLE ONE of the 12 AuditAction enum values was recorded in audit_log!
		List<AuditLog> claim1Audits = auditService.findForClaim(claim1.id());
		List<AuditLog> claim2Audits = auditService.findForClaim(claim2.id());
		List<AuditLog> claim3Audits = auditService.findForClaim(claim3.id());

		assertThat(claim1Audits).extracting(AuditLog::getAction).containsExactly(
				AuditAction.CLAIM_SUBMITTED.name(),
				AuditAction.DOCUMENT_UPLOADED.name(),
				AuditAction.CLAIM_ASSIGNED.name(),
				AuditAction.CLAIM_RELEASED.name(),
				AuditAction.CLAIM_ASSIGNED.name(),
				AuditAction.CLAIM_REASSIGNED.name(),
				AuditAction.INFORMATION_REQUESTED.name(),
				AuditAction.INFORMATION_PROVIDED.name(),
				AuditAction.CLAIM_APPROVED.name(),
				AuditAction.CLAIM_SETTLED.name()
		);

		Set<AuditAction> observedActions = EnumSet.noneOf(AuditAction.class);
		for (List<AuditLog> batch : List.of(userAudits, claim1Audits, claim2Audits, claim3Audits)) {
			for (AuditLog row : batch) {
				observedActions.add(AuditAction.valueOf(row.getAction()));
				assertThat(row.getCreatedAt()).isNotNull();
				assertThat(row.getActorId()).isNotNull();
				assertThat(row.getActorRole()).isNotBlank();
			}
		}
		assertThat(observedActions).containsExactlyInAnyOrder(AuditAction.values());

		// Spot-check key audit row fields across all actions
		AuditLog submittedRow = claim1Audits.get(0);
		assertThat(submittedRow.getActorId()).isEqualTo(registeredClaimant.id());
		assertThat(submittedRow.getDetails())
				.containsEntry("toStatus", "PENDING_ASSIGNMENT")
				.containsEntry("claimType", "MOTOR")
				.containsEntry("estimatedLoss", "4500.00");

		AuditLog releasedRow = claim1Audits.get(3);
		assertThat(releasedRow.getActorId()).isEqualTo(officerA.getId());
		assertThat(releasedRow.getActorRole()).isEqualTo("OFFICER");
		assertThat(releasedRow.getDetails())
				.containsEntry("reason", internalReleaseReason)
				.containsEntry("officerId", officerA.getId().intValue());

		AuditLog reassignedRow = claim1Audits.get(5);
		assertThat(reassignedRow.getActorId()).isEqualTo(manager.getId());
		assertThat(reassignedRow.getActorRole()).isEqualTo("MANAGER");
		assertThat(reassignedRow.getDetails())
				.containsEntry("reason", internalReassignReason);

		AuditLog withdrawnRow = claim2Audits.get(1);
		assertThat(withdrawnRow.getAction()).isEqualTo(AuditAction.CLAIM_WITHDRAWN.name());
		assertThat(withdrawnRow.getActorId()).isEqualTo(registeredClaimant.id());
		assertThat(withdrawnRow.getDetails()).containsEntry("reason", withdrawalReason);

		AuditLog rejectedRow = claim3Audits.get(3);
		assertThat(rejectedRow.getAction()).isEqualTo(AuditAction.CLAIM_REJECTED.name());
		assertThat(rejectedRow.getActorId()).isEqualTo(manager.getId());
		assertThat(rejectedRow.getActorRole()).isEqualTo("MANAGER");
		assertThat(rejectedRow.getDetails())
				.containsEntry("reason", rejectionReason)
				.containsEntry("decidedByRole", "MANAGER")
				.containsEntry("override", true)
				.containsKey("closedRequestId");

		// === Timeline API verification (AC 3, AC 4, AC 5, OQ-10) ===

		// AC 3: Manager and assigned Officer B see ALL 10 events oldest-first with real names & internal reasons
		for (String staffToken : List.of(managerToken, tokenB)) {
			mockMvc.perform(get("/api/claims/{id}/timeline", claim1.id()).with(bearer(staffToken)))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$", hasSize(10)))
					.andExpect(jsonPath("$[0].action").value("CLAIM_SUBMITTED"))
					.andExpect(jsonPath("$[0].at").isNotEmpty())
					.andExpect(jsonPath("$[0].actor.id").value(registeredClaimant.id()))
					.andExpect(jsonPath("$[0].actor.name").value("Aisha Rahman"))
					.andExpect(jsonPath("$[0].actor.role").value("CLAIMANT"))
					.andExpect(jsonPath("$[0].summary").value("Claim submitted"))
					.andExpect(jsonPath("$[2].action").value("CLAIM_ASSIGNED"))
					.andExpect(jsonPath("$[2].actor.name").value("Officer Alpha"))
					.andExpect(jsonPath("$[3].action").value("CLAIM_RELEASED"))
					.andExpect(jsonPath("$[3].actor.name").value("Officer Alpha"))
					.andExpect(jsonPath("$[3].details.reason").value(internalReleaseReason))
					.andExpect(jsonPath("$[5].action").value("CLAIM_REASSIGNED"))
					.andExpect(jsonPath("$[5].actor.name").value("Manager One"))
					.andExpect(jsonPath("$[5].summary").value("Claim reassigned to Officer Beta"))
					.andExpect(jsonPath("$[5].details.reason").value(internalReassignReason))
					.andExpect(jsonPath("$[6].action").value("INFORMATION_REQUESTED"))
					.andExpect(jsonPath("$[6].actor.name").value("Officer Beta"))
					.andExpect(jsonPath("$[6].details.message").value(infoRequestMsg))
					.andExpect(jsonPath("$[8].action").value("CLAIM_APPROVED"))
					.andExpect(jsonPath("$[8].actor.name").value("Manager One"))
					.andExpect(jsonPath("$[8].details.override").value(true))
					.andExpect(jsonPath("$[9].action").value("CLAIM_SETTLED"))
					.andExpect(jsonPath("$[9].actor.name").value("Officer Beta"))
					.andExpect(jsonPath("$[9].details.note").value(settleNote));
		}

		// Officer A (no longer assigned to claim 1) -> 403 CLAIM_NOT_ASSIGNED_TO_YOU
		mockMvc.perform(get("/api/claims/{id}/timeline", claim1.id()).with(bearer(tokenA)))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// AC 4 & OQ-10: Owning claimant gets 9 events (CLAIM_REASSIGNED hidden), staff masked as "Claims officer",
		// internal release/reassign reasons & officerIds completely absent from the JSON payload!
		MvcResult claimantTimelineResult = mockMvc.perform(get("/api/claims/{id}/timeline", claim1.id())
						.with(bearer(claimantToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(9)))
				// 0: CLAIM_SUBMITTED -> claimant's own name visible
				.andExpect(jsonPath("$[0].action").value("CLAIM_SUBMITTED"))
				.andExpect(jsonPath("$[0].actor.id").value(registeredClaimant.id()))
				.andExpect(jsonPath("$[0].actor.name").value("Aisha Rahman"))
				.andExpect(jsonPath("$[0].actor.role").value("CLAIMANT"))
				.andExpect(jsonPath("$[0].summary").value("Claim submitted"))
				// 1: DOCUMENT_UPLOADED
				.andExpect(jsonPath("$[1].action").value("DOCUMENT_UPLOADED"))
				.andExpect(jsonPath("$[1].details.fileName").value("police-report.pdf"))
				// 2: CLAIM_ASSIGNED -> masked actor + spec summary + no officerId
				.andExpect(jsonPath("$[2].action").value("CLAIM_ASSIGNED"))
				.andExpect(jsonPath("$[2].actor.id").value(nullValue()))
				.andExpect(jsonPath("$[2].actor.name").value("Claims officer"))
				.andExpect(jsonPath("$[2].actor.role").value("OFFICER"))
				.andExpect(jsonPath("$[2].summary").value("A claims officer started reviewing your claim"))
				.andExpect(jsonPath("$[2].details.toStatus").value("UNDER_REVIEW"))
				.andExpect(jsonPath("$[2].details.officerId").doesNotExist())
				// 3: CLAIM_RELEASED -> masked actor + spec summary + reason & officerId stripped
				.andExpect(jsonPath("$[3].action").value("CLAIM_RELEASED"))
				.andExpect(jsonPath("$[3].actor.id").value(nullValue()))
				.andExpect(jsonPath("$[3].actor.name").value("Claims officer"))
				.andExpect(jsonPath("$[3].summary").value("Your claim is waiting for an officer"))
				.andExpect(jsonPath("$[3].details.toStatus").value("PENDING_ASSIGNMENT"))
				.andExpect(jsonPath("$[3].details.reason").doesNotExist())
				.andExpect(jsonPath("$[3].details.officerId").doesNotExist())
				// 4: Second CLAIM_ASSIGNED (CLAIM_REASSIGNED skipped!)
				.andExpect(jsonPath("$[4].action").value("CLAIM_ASSIGNED"))
				// 5: INFORMATION_REQUESTED -> message visible, officer masked
				.andExpect(jsonPath("$[5].action").value("INFORMATION_REQUESTED"))
				.andExpect(jsonPath("$[5].actor.id").value(nullValue()))
				.andExpect(jsonPath("$[5].actor.name").value("Claims officer"))
				.andExpect(jsonPath("$[5].details.message").value(infoRequestMsg))
				// 6: INFORMATION_PROVIDED -> claimant own identity + documentIds visible
				.andExpect(jsonPath("$[6].action").value("INFORMATION_PROVIDED"))
				.andExpect(jsonPath("$[6].actor.name").value("Aisha Rahman"))
				.andExpect(jsonPath("$[6].details.documentIds[0]").value(uploadedDoc.id()))
				// 7: CLAIM_APPROVED -> amount & note visible, manager name & override stripped
				.andExpect(jsonPath("$[7].action").value("CLAIM_APPROVED"))
				.andExpect(jsonPath("$[7].actor.id").value(nullValue()))
				.andExpect(jsonPath("$[7].actor.name").value("Claims officer"))
				.andExpect(jsonPath("$[7].summary").value("Claim approved for USD 4150.00"))
				.andExpect(jsonPath("$[7].details.settlementAmount").value("4150.00"))
				.andExpect(jsonPath("$[7].details.note").value(approvalNote))
				.andExpect(jsonPath("$[7].details.override").doesNotExist())
				// 8: CLAIM_SETTLED -> amount visible, officer masked
				.andExpect(jsonPath("$[8].action").value("CLAIM_SETTLED"))
				.andExpect(jsonPath("$[8].actor.id").value(nullValue()))
				.andExpect(jsonPath("$[8].actor.name").value("Claims officer"))
				.andExpect(jsonPath("$[8].details.settlementAmount").value("4150.00"))
				.andReturn();

		String claimantRawJson = claimantTimelineResult.getResponse().getContentAsString();
		assertThat(claimantRawJson)
				.doesNotContain("Officer Alpha")
				.doesNotContain("Officer Beta")
				.doesNotContain("Manager One")
				.doesNotContain("CLAIM_REASSIGNED")
				.doesNotContain("USER_REGISTERED")
				.doesNotContain(internalReleaseReason)
				.doesNotContain(internalReassignReason);

		// Claimant sees withdrawal reason on Claim 2 and rejection reason on Claim 3 (with manager masked)
		mockMvc.perform(get("/api/claims/{id}/timeline", claim2.id()).with(bearer(claimantToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[1].action").value("CLAIM_WITHDRAWN"))
				.andExpect(jsonPath("$[1].details.reason").value(withdrawalReason));

		mockMvc.perform(get("/api/claims/{id}/timeline", claim3.id()).with(bearer(claimantToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(4)))
				.andExpect(jsonPath("$[3].action").value("CLAIM_REJECTED"))
				.andExpect(jsonPath("$[3].actor.id").value(nullValue()))
				.andExpect(jsonPath("$[3].actor.name").value("Claims officer"))
				.andExpect(jsonPath("$[3].details.reason").value(rejectionReason))
				.andExpect(jsonPath("$[3].details.closedRequestId").doesNotExist())
				.andExpect(jsonPath("$[3].details.override").doesNotExist());

		// AC 5: Another claimant gets 404 CLAIM_NOT_FOUND
		mockMvc.perform(get("/api/claims/{id}/timeline", claim1.id()).with(bearer(otherClaimantToken)))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));

		// Non-existent claim -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(get("/api/claims/{id}/timeline", 999999L).with(bearer(managerToken)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));

		// Unauthenticated -> 401 UNAUTHENTICATED
		mockMvc.perform(get("/api/claims/{id}/timeline", claim1.id()))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void officerCanReadTimelineForQueueClaimButNotAnotherOfficersAssignedClaim() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha2@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer Alpha", "alpha2@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer Beta", "beta2@example.test", "Password123!", UserRole.OFFICER);

		String claimantToken = tokenFor(claimant);
		String tokenA = tokenFor(officerA);
		String tokenB = tokenFor(officerB);
		LocalDate date = LocalDate.now(clock).minusDays(1);

		ClaimDetailResponse claim = submitClaim(claimantToken, ClaimType.MOTOR, "XA", date, "Queue visibility test.", "1000.00");
		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(tokenA))).andExpect(status().isOk());
		mockMvc.perform(post("/api/claims/{id}/release", claim.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "Released back to shared queue."))))
				.andExpect(status().isOk());

		// While back in PENDING_ASSIGNMENT queue, Officer B can read the full timeline including Officer A's release reason
		mockMvc.perform(get("/api/claims/{id}/timeline", claim.id()).with(bearer(tokenB)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(3)))
				.andExpect(jsonPath("$[2].action").value("CLAIM_RELEASED"))
				.andExpect(jsonPath("$[2].actor.name").value("Officer Alpha"))
				.andExpect(jsonPath("$[2].details.reason").value("Released back to shared queue."));

		// Once Officer A picks it up again, Officer B gets 403
		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(tokenA))).andExpect(status().isOk());
		mockMvc.perform(get("/api/claims/{id}/timeline", claim.id()).with(bearer(tokenB)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));
	}
}
