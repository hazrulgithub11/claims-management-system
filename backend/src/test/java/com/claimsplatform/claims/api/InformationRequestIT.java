package com.claimsplatform.claims.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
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
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.domain.ClaimInformationRequest;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.claims.domain.InformationRequestStatus;
import com.claimsplatform.claims.infrastructure.ClaimInformationRequestRepository;
import com.claimsplatform.claims.infrastructure.ClaimRepository;
import com.claimsplatform.documents.api.dto.DocumentResponse;
import com.claimsplatform.documents.infrastructure.ClaimDocumentRepository;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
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

class InformationRequestIT extends AbstractIntegrationTest {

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
	private ClaimRepository claimRepository;

	@Autowired
	private ClaimInformationRequestRepository informationRequestRepository;

	@Autowired
	private ClaimDocumentRepository documentRepository;

	@Autowired
	private AuditService auditService;

	@Autowired
	private Clock clock;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void cleanUp() {
		jdbcTemplate.execute(
				"TRUNCATE TABLE audit_log, claim_documents, claim_information_requests, claim_assignments, claims, users RESTART IDENTITY CASCADE"
		);
	}

	@Test
	void fullInformationLoopWithDocumentLinkingMaskingAndSecondRound() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "officer1@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String officerToken = tokenFor(officer);
		String managerToken = tokenFor(manager);

		ClaimDetailResponse claim = submitClaim(
				claimantToken,
				ClaimType.MOTOR,
				"XA",
				LocalDate.now(clock).minusDays(2),
				"Rear bumper and taillight damaged in car park.",
				"3500.00"
		);

		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(officerToken)))
				.andExpect(status().isOk());

		// Round 1: Officer requests info -> INFORMATION_REQUESTED + OPEN request + audit
		mockMvc.perform(post("/api/claims/{id}/request-information", claim.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"message", "  Please upload the police report and repair estimate.  "
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("INFORMATION_REQUESTED"))
				.andExpect(jsonPath("$.openInformationRequest.requestMessage").value("Please upload the police report and repair estimate."))
				.andExpect(jsonPath("$.openInformationRequest.requestedBy.id").value(officer.getId()))
				.andExpect(jsonPath("$.openInformationRequest.requestedBy.name").value("Officer One"))
				.andExpect(jsonPath("$.openInformationRequest.status").value("OPEN"))
				.andExpect(jsonPath("$.allowedActions").isEmpty());

		// Claimant sees openInformationRequest with masked officer name (OQ-10)
		mockMvc.perform(get("/api/claims/{id}", claim.id()).with(bearer(claimantToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("INFORMATION_REQUESTED"))
				.andExpect(jsonPath("$.openInformationRequest.requestMessage").value("Please upload the police report and repair estimate."))
				.andExpect(jsonPath("$.openInformationRequest.requestedBy.id").value(nullValue()))
				.andExpect(jsonPath("$.openInformationRequest.requestedBy.name").value("Claims officer"))
				.andExpect(jsonPath("$.allowedActions", containsInAnyOrder("RESPOND_INFORMATION", "UPLOAD_DOCUMENT")));

		// GET /information-requests masks officer name for claimant and shows real name for manager/officer
		mockMvc.perform(get("/api/claims/{id}/information-requests", claim.id()).with(bearer(claimantToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].status").value("OPEN"))
				.andExpect(jsonPath("$[0].requestedBy.id").value(nullValue()))
				.andExpect(jsonPath("$[0].requestedBy.name").value("Claims officer"))
				.andExpect(jsonPath("$[0].documents").isEmpty());

		mockMvc.perform(get("/api/claims/{id}/information-requests", claim.id()).with(bearer(managerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].requestedBy.id").value(officer.getId()))
				.andExpect(jsonPath("$[0].requestedBy.name").value("Officer One"));

		// Claimant uploads supporting document
		byte[] pdfBytes = "%PDF-1.7 police report".getBytes(StandardCharsets.US_ASCII);
		MvcResult uploadRes = mockMvc.perform(multipart("/api/claims/{id}/documents", claim.id())
						.file(new MockMultipartFile("file", "police-report.pdf", "application/pdf", pdfBytes))
						.with(bearer(claimantToken)))
				.andExpect(status().isCreated())
				.andReturn();
		DocumentResponse uploadedDoc = jsonMapper.readValue(uploadRes.getResponse().getContentAsString(), DocumentResponse.class);

		// Claimant responds with message + linked documentId
		mockMvc.perform(post("/api/claims/{id}/respond-information", claim.id())
						.with(bearer(claimantToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"message", "Police report attached as requested.",
								"documentIds", List.of(uploadedDoc.id())
						))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
				.andExpect(jsonPath("$.openInformationRequest").value(nullValue()))
				.andExpect(jsonPath("$.allowedActions", containsInAnyOrder("UPLOAD_DOCUMENT")));

		List<ClaimInformationRequest> savedReqs = informationRequestRepository.findByClaimIdOrderByRequestedAtAscIdAsc(claim.id());
		assertThat(savedReqs).hasSize(1);
		ClaimInformationRequest round1 = savedReqs.getFirst();
		assertThat(round1.getStatus()).isEqualTo(InformationRequestStatus.RESPONDED);
		assertThat(round1.getResponseMessage()).isEqualTo("Police report attached as requested.");
		assertThat(round1.getRespondedBy()).isEqualTo(claimant.getId());
		assertThat(round1.getRespondedAt()).isNotNull();

		// Linked document reflects informationRequestId in DB and GET /information-requests
		assertThat(documentRepository.findById(uploadedDoc.id()).orElseThrow().getInformationRequestId())
				.isEqualTo(round1.getId());

		mockMvc.perform(get("/api/claims/{id}/information-requests", claim.id()).with(bearer(officerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].status").value("RESPONDED"))
				.andExpect(jsonPath("$[0].responseMessage").value("Police report attached as requested."))
				.andExpect(jsonPath("$[0].respondedAt").isNotEmpty())
				.andExpect(jsonPath("$[0].documents.length()").value(1))
				.andExpect(jsonPath("$[0].documents[0].id").value(uploadedDoc.id()))
				.andExpect(jsonPath("$[0].documents[0].fileName").value("police-report.pdf"));

		// Verify audit rows for INFORMATION_REQUESTED and INFORMATION_PROVIDED
		List<AuditLog> audits = auditService.findForClaim(claim.id());
		AuditLog reqAudit = audits.stream()
				.filter(a -> AuditAction.INFORMATION_REQUESTED.name().equals(a.getAction()))
				.findFirst()
				.orElseThrow();
		assertThat(reqAudit.getActorId()).isEqualTo(officer.getId());
		assertThat(reqAudit.getActorRole()).isEqualTo("OFFICER");
		assertThat(reqAudit.getDetails())
				.containsEntry("fromStatus", "UNDER_REVIEW")
				.containsEntry("toStatus", "INFORMATION_REQUESTED")
				.containsEntry("requestId", round1.getId().intValue())
				.containsEntry("message", "Please upload the police report and repair estimate.");

		AuditLog respAudit = audits.stream()
				.filter(a -> AuditAction.INFORMATION_PROVIDED.name().equals(a.getAction()))
				.findFirst()
				.orElseThrow();
		assertThat(respAudit.getActorId()).isEqualTo(claimant.getId());
		assertThat(respAudit.getActorRole()).isEqualTo("CLAIMANT");
		assertThat(respAudit.getDetails())
				.containsEntry("fromStatus", "INFORMATION_REQUESTED")
				.containsEntry("toStatus", "UNDER_REVIEW")
				.containsEntry("requestId", round1.getId().intValue())
				.containsEntry("documentIds", List.of(uploadedDoc.id().intValue()));

		// Round 2: Officer can request a second round and claimant responds without documents
		mockMvc.perform(post("/api/claims/{id}/request-information", claim.id())
						.with(bearer(officerToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "Please confirm workshop name."))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("INFORMATION_REQUESTED"));

		mockMvc.perform(post("/api/claims/{id}/respond-information", claim.id())
						.with(bearer(claimantToken))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "Apex Auto Repairs."))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UNDER_REVIEW"));

		mockMvc.perform(get("/api/claims/{id}/information-requests", claim.id()).with(bearer(officerToken)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].status").value("RESPONDED"))
				.andExpect(jsonPath("$[1].status").value("RESPONDED"))
				.andExpect(jsonPath("$[1].responseMessage").value("Apex Auto Repairs."));
	}

	@Test
	void enforcesAuthorizationStateGuardsValidationAndCrossClaimDocumentRejection() throws Exception {
		User claimantA = createUser("Claimant A", "ca@example.test", "Password123!", UserRole.CLAIMANT);
		User claimantB = createUser("Claimant B", "cb@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer A", "oa@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer B", "ob@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager", "m@example.test", "Password123!", UserRole.MANAGER);

		String tokenCA = tokenFor(claimantA);
		String tokenCB = tokenFor(claimantB);
		String tokenOA = tokenFor(officerA);
		String tokenOB = tokenFor(officerB);
		String tokenM = tokenFor(manager);
		LocalDate date = LocalDate.now(clock).minusDays(1);

		ClaimDetailResponse claimA = submitClaim(tokenCA, ClaimType.MOTOR, "XA", date, "Claim A collision damage.", "2200.00");
		ClaimDetailResponse claimB = submitClaim(tokenCB, ClaimType.PROPERTY, "XB", date, "Claim B storm damage.", "1900.00");
		ClaimDetailResponse pendingClaim = submitClaim(tokenCA, ClaimType.MOTOR, "XA", date, "Still pending in queue.", "1100.00");

		// Upload doc on claimB
		MvcResult docBRes = mockMvc.perform(multipart("/api/claims/{id}/documents", claimB.id())
						.file(new MockMultipartFile("file", "other.pdf", "application/pdf", "%PDF-1.7 other".getBytes(StandardCharsets.US_ASCII)))
						.with(bearer(tokenCB)))
				.andExpect(status().isCreated())
				.andReturn();
		DocumentResponse docB = jsonMapper.readValue(docBRes.getResponse().getContentAsString(), DocumentResponse.class);

		mockMvc.perform(post("/api/claims/{id}/assign", claimA.id()).with(bearer(tokenOA)))
				.andExpect(status().isOk());

		String validReq = jsonMapper.writeValueAsString(Map.of("message", "Please provide witness contact details."));

		// Officer B cannot request info on Officer A's claim -> 403 CLAIM_NOT_ASSIGNED_TO_YOU
		mockMvc.perform(post("/api/claims/{id}/request-information", claimA.id())
						.with(bearer(tokenOB))
						.contentType(MediaType.APPLICATION_JSON)
						.content(validReq))
				.andExpect(status().isForbidden())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// Manager and Claimant cannot call request-information -> 403 FORBIDDEN (AC 11)
		for (String forbiddenToken : List.of(tokenM, tokenCA)) {
			mockMvc.perform(post("/api/claims/{id}/request-information", claimA.id())
							.with(bearer(forbiddenToken))
							.contentType(MediaType.APPLICATION_JSON)
							.content(validReq))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}

		// Requesting info on PENDING_ASSIGNMENT -> 409 INVALID_STATE_TRANSITION
		mockMvc.perform(post("/api/claims/{id}/request-information", pendingClaim.id())
						.with(bearer(tokenOA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(validReq))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

		// Too-short message -> 400 VALIDATION_FAILED
		mockMvc.perform(post("/api/claims/{id}/request-information", claimA.id())
						.with(bearer(tokenOA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "hi"))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("message")));

		// Responding when claim is UNDER_REVIEW (not INFORMATION_REQUESTED) -> 409 INVALID_STATE_TRANSITION
		mockMvc.perform(post("/api/claims/{id}/respond-information", claimA.id())
						.with(bearer(tokenCA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "Premature reply"))))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

		// Officer A opens an info request
		mockMvc.perform(post("/api/claims/{id}/request-information", claimA.id())
						.with(bearer(tokenOA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(validReq))
				.andExpect(status().isOk());

		// Requesting info again while already INFORMATION_REQUESTED -> 409 INVALID_STATE_TRANSITION
		mockMvc.perform(post("/api/claims/{id}/request-information", claimA.id())
						.with(bearer(tokenOA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(validReq))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

		// AC 4: Claimant B responding on Claimant A's claim -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(post("/api/claims/{id}/respond-information", claimA.id())
						.with(bearer(tokenCB))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("message", "Sneaky response"))))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));

		// Claimant B listing info requests on Claim A -> 404; Officer B listing -> 403
		mockMvc.perform(get("/api/claims/{id}/information-requests", claimA.id()).with(bearer(tokenCB)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));

		mockMvc.perform(get("/api/claims/{id}/information-requests", claimA.id()).with(bearer(tokenOB)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		// Linking a document from another claim fails with 400 and rolls back state change
		mockMvc.perform(post("/api/claims/{id}/respond-information", claimA.id())
						.with(bearer(tokenCA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of(
								"message", "Trying to link someone else's document.",
								"documentIds", List.of(docB.id())
						))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("documentIds")));

		// Claim must still be INFORMATION_REQUESTED and have no INFORMATION_PROVIDED audit row
		assertThat(claimRepository.findById(claimA.id()).orElseThrow().getStatus())
				.isEqualTo(ClaimStatus.INFORMATION_REQUESTED);
		assertThat(auditService.findForClaim(claimA.id()))
				.noneMatch(a -> AuditAction.INFORMATION_PROVIDED.name().equals(a.getAction()));
	}
}
