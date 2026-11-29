package com.claimsplatform.documents.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.documents.api.dto.DocumentResponse;
import com.claimsplatform.documents.domain.ClaimDocument;
import com.claimsplatform.documents.domain.DocumentFileValidator;
import com.claimsplatform.documents.infrastructure.ClaimDocumentRepository;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

class DocumentManagementIT extends AbstractIntegrationTest {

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
	private ClaimDocumentRepository documentRepository;

	@Autowired
	private ClaimLifecycleService claimLifecycleService;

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
	void uploadListAndDownloadHappyPathAcrossPdfJpegPngAndRoleScopedAccess() throws Exception {
		User claimant = createUser("Aisha Rahman", "aisha@example.test", "Password123!", UserRole.CLAIMANT);
		User officerA = createUser("Officer Alpha", "officera@example.test", "Password123!", UserRole.OFFICER);
		User officerB = createUser("Officer Beta", "officerb@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "manager@example.test", "Password123!", UserRole.MANAGER);

		String claimantToken = tokenFor(claimant);
		String tokenA = tokenFor(officerA);
		String tokenB = tokenFor(officerB);
		String managerToken = tokenFor(manager);

		ClaimDetailResponse claim = submitClaim(
				claimantToken,
				ClaimType.MOTOR,
				"XA",
				LocalDate.now(clock).minusDays(2),
				"Collision at intersection with headlight damage.",
				"3200.00"
		);

		byte[] pdfPayload = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n%%EOF".getBytes(StandardCharsets.US_ASCII);
		byte[] jpegPayload = new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46 };
		byte[] pngPayload = new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00 };

		// AC 1: PDF upload on PENDING_ASSIGNMENT (also tests filename traversal sanitisation)
		MockMultipartFile pdfFile = new MockMultipartFile("file", "../../police-report.pdf", "application/pdf", pdfPayload);
		MvcResult pdfResult = mockMvc.perform(multipart("/api/claims/{id}/documents", claim.id())
						.file(pdfFile)
						.with(bearer(claimantToken)))
				.andExpect(status().isCreated())
				.andExpect(header().exists(HttpHeaders.LOCATION))
				.andExpect(jsonPath("$.fileName").value("police-report.pdf"))
				.andExpect(jsonPath("$.fileType").value("application/pdf"))
				.andExpect(jsonPath("$.sizeBytes").value(pdfPayload.length))
				.andExpect(jsonPath("$.uploadedBy.id").value(claimant.getId()))
				.andExpect(jsonPath("$.uploadedBy.name").value("Aisha Rahman"))
				.andExpect(jsonPath("$.uploadedAt").isNotEmpty())
				.andExpect(jsonPath("$.informationRequestId").value(nullValue()))
				.andReturn();

		DocumentResponse pdfDoc = jsonMapper.readValue(pdfResult.getResponse().getContentAsString(), DocumentResponse.class);
		assertThat(pdfResult.getResponse().getHeader(HttpHeaders.LOCATION))
				.isEqualTo("/api/claims/" + claim.id() + "/documents/" + pdfDoc.id() + "/content");

		ClaimDocument persistedPdf = documentRepository.findById(pdfDoc.id()).orElseThrow();
		assertThat(persistedPdf.getStoragePath()).matches("^" + claim.id() + "/[0-9a-f-]{36}\\.pdf$");
		Path diskFile = tempStorageDir.resolve(persistedPdf.getStoragePath());
		assertThat(Files.exists(diskFile)).isTrue();
		assertThat(Files.readAllBytes(diskFile)).isEqualTo(pdfPayload);

		// Audit entry DOCUMENT_UPLOADED written
		List<AuditLog> docAudits = auditService.findForClaim(claim.id()).stream()
				.filter(a -> AuditAction.DOCUMENT_UPLOADED.name().equals(a.getAction()))
				.toList();
		assertThat(docAudits).hasSize(1);
		assertThat(docAudits.getFirst().getActorId()).isEqualTo(claimant.getId());
		assertThat(docAudits.getFirst().getActorRole()).isEqualTo("CLAIMANT");
		assertThat(docAudits.getFirst().getDetails())
				.containsEntry("documentId", pdfDoc.id().intValue())
				.containsEntry("fileName", "police-report.pdf");

		// Officer can read/download while claim is in shared queue (PENDING_ASSIGNMENT)
		mockMvc.perform(get("/api/claims/{id}/documents", claim.id()).with(bearer(tokenB)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));

		// Officer A picks up -> UNDER_REVIEW; claimant can still upload JPEG
		mockMvc.perform(post("/api/claims/{id}/assign", claim.id()).with(bearer(tokenA)))
				.andExpect(status().isOk());

		MockMultipartFile jpegFile = new MockMultipartFile("file", "bumper.jpg", "image/jpeg", jpegPayload);
		mockMvc.perform(multipart("/api/claims/{id}/documents", claim.id())
						.file(jpegFile)
						.with(bearer(claimantToken)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.fileName").value("bumper.jpg"))
				.andExpect(jsonPath("$.fileType").value("image/jpeg"));

		// Transition to INFORMATION_REQUESTED -> claimant can still upload PNG
		claimLifecycleService.requestInformation(claim.id());
		MockMultipartFile pngFile = new MockMultipartFile("file", "sketch.png", "image/png", pngPayload);
		mockMvc.perform(multipart("/api/claims/{id}/documents", claim.id())
						.file(pngFile)
						.with(bearer(claimantToken)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.fileName").value("sketch.png"))
				.andExpect(jsonPath("$.fileType").value("image/png"));

		// AC 6: Assigned officer, manager, and claimant see all 3 documents oldest first
		for (String viewerToken : List.of(claimantToken, tokenA, managerToken)) {
			mockMvc.perform(get("/api/claims/{id}/documents", claim.id()).with(bearer(viewerToken)))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.length()").value(3))
					.andExpect(jsonPath("$[0].fileName").value("police-report.pdf"))
					.andExpect(jsonPath("$[1].fileName").value("bumper.jpg"))
					.andExpect(jsonPath("$[2].fileName").value("sketch.png"));

			mockMvc.perform(get("/api/claims/{id}/documents/{docId}/content", claim.id(), pdfDoc.id())
							.with(bearer(viewerToken)))
					.andExpect(status().isOk())
					.andExpect(content().contentType("application/pdf"))
					.andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"police-report.pdf\""))
					.andExpect(header().string("X-Content-Type-Options", "nosniff"))
					.andExpect(content().bytes(pdfPayload));
		}

		// AC 7: Unassigned officer B gets 403 CLAIM_NOT_ASSIGNED_TO_YOU on list & download
		mockMvc.perform(get("/api/claims/{id}/documents", claim.id()).with(bearer(tokenB)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		mockMvc.perform(get("/api/claims/{id}/documents/{docId}/content", claim.id(), pdfDoc.id())
						.with(bearer(tokenB)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));
	}

	@Test
	void enforcesSizeTypeRbacCrossClaimIsolationAndLockedStatuses() throws Exception {
		User claimantA = createUser("Claimant A", "ca@example.test", "Password123!", UserRole.CLAIMANT);
		User claimantB = createUser("Claimant B", "cb@example.test", "Password123!", UserRole.CLAIMANT);
		User officer = createUser("Officer One", "o1@example.test", "Password123!", UserRole.OFFICER);
		User manager = createUser("Manager One", "m1@example.test", "Password123!", UserRole.MANAGER);

		String tokenA = tokenFor(claimantA);
		String tokenB = tokenFor(claimantB);
		String officerToken = tokenFor(officer);
		String managerToken = tokenFor(manager);
		LocalDate date = LocalDate.now(clock).minusDays(1);

		ClaimDetailResponse claimA = submitClaim(tokenA, ClaimType.MOTOR, "XA", date, "Claim A motor accident.", "2000.00");
		ClaimDetailResponse claimB = submitClaim(tokenB, ClaimType.PROPERTY, "XB", date, "Claim B roof leak.", "1500.00");
		ClaimDetailResponse withdrawnClaim = submitClaim(tokenA, ClaimType.MOTOR, "XA", date, "Claim to withdraw.", "1000.00");
		ClaimDetailResponse approvedClaim = submitClaim(tokenA, ClaimType.MOTOR, "XA", date, "Claim to approve.", "1800.00");

		byte[] validPdf = "%PDF-1.7 content".getBytes(StandardCharsets.US_ASCII);

		// Upload one doc on claimA
		MvcResult uploadA = mockMvc.perform(multipart("/api/claims/{id}/documents", claimA.id())
						.file(new MockMultipartFile("file", "invoice.pdf", "application/pdf", validPdf))
						.with(bearer(tokenA)))
				.andExpect(status().isCreated())
				.andReturn();
		DocumentResponse docA = jsonMapper.readValue(uploadA.getResponse().getContentAsString(), DocumentResponse.class);

		// AC 2: >10 MB -> 413 FILE_TOO_LARGE
		byte[] oversized = new byte[(int) DocumentFileValidator.MAX_FILE_SIZE_BYTES + 1024];
		oversized[0] = '%';
		oversized[1] = 'P';
		oversized[2] = 'D';
		oversized[3] = 'F';
		mockMvc.perform(multipart("/api/claims/{id}/documents", claimA.id())
						.file(new MockMultipartFile("file", "big.pdf", "application/pdf", oversized))
						.with(bearer(tokenA)))
				.andExpect(status().isContentTooLarge())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));

		// AC 3: .exe & spoofed magic bytes -> 415 UNSUPPORTED_FILE_TYPE
		mockMvc.perform(multipart("/api/claims/{id}/documents", claimA.id())
						.file(new MockMultipartFile("file", "malware.exe", "application/octet-stream", new byte[] { 'M', 'Z', 1, 2 }))
						.with(bearer(tokenA)))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));

		mockMvc.perform(multipart("/api/claims/{id}/documents", claimA.id())
						.file(new MockMultipartFile("file", "spoofed.pdf", "application/pdf", "plain text not pdf".getBytes(StandardCharsets.UTF_8)))
						.with(bearer(tokenA)))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));

		// Empty file -> 400 VALIDATION_FAILED
		mockMvc.perform(multipart("/api/claims/{id}/documents", claimA.id())
						.file(new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]))
						.with(bearer(tokenA)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field", hasItem("file")));

		// Missing file part -> 400 VALIDATION_FAILED
		mockMvc.perform(multipart("/api/claims/{id}/documents", claimA.id())
						.with(bearer(tokenA)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

		// DOC-6 / OQ-11: Officer & Manager cannot upload -> 403 FORBIDDEN
		for (String staffToken : List.of(officerToken, managerToken)) {
			mockMvc.perform(multipart("/api/claims/{id}/documents", claimA.id())
							.file(new MockMultipartFile("file", "staff.pdf", "application/pdf", validPdf))
							.with(bearer(staffToken)))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}

		// AC 5: Another claimant cannot upload, list, or download -> 404 CLAIM_NOT_FOUND
		mockMvc.perform(multipart("/api/claims/{id}/documents", claimA.id())
						.file(new MockMultipartFile("file", "other.pdf", "application/pdf", validPdf))
						.with(bearer(tokenB)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));

		mockMvc.perform(get("/api/claims/{id}/documents", claimA.id()).with(bearer(tokenB)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));

		mockMvc.perform(get("/api/claims/{id}/documents/{docId}/content", claimA.id(), docA.id())
						.with(bearer(tokenB)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));

		// AC 8: Document id from claimA requested under claimB path (by manager who can read both) -> 404
		mockMvc.perform(get("/api/claims/{id}/documents/{docId}/content", claimB.id(), docA.id())
						.with(bearer(managerToken)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("DOCUMENT_NOT_FOUND"));

		// AC 4: Upload on WITHDRAWN and APPROVED claims -> 409 DOCUMENTS_LOCKED
		mockMvc.perform(post("/api/claims/{id}/withdraw", withdrawnClaim.id())
						.with(bearer(tokenA))
						.contentType(MediaType.APPLICATION_JSON)
						.content(jsonMapper.writeValueAsString(Map.of("reason", "No longer pursuing this claim."))))
				.andExpect(status().isOk());

		mockMvc.perform(multipart("/api/claims/{id}/documents", withdrawnClaim.id())
						.file(new MockMultipartFile("file", "late.pdf", "application/pdf", validPdf))
						.with(bearer(tokenA)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DOCUMENTS_LOCKED"));

		mockMvc.perform(post("/api/claims/{id}/assign", approvedClaim.id()).with(bearer(officerToken)))
				.andExpect(status().isOk());
		claimLifecycleService.approve(approvedClaim.id(), new BigDecimal("1500.00"), UserRole.OFFICER);

		mockMvc.perform(multipart("/api/claims/{id}/documents", approvedClaim.id())
						.file(new MockMultipartFile("file", "after-approval.pdf", "application/pdf", validPdf))
						.with(bearer(tokenA)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DOCUMENTS_LOCKED"));
	}

	@Test
	void enforcesMaximumTwentyDocumentsPerClaim() throws Exception {
		User claimant = createUser("Uploader", "uploader@example.test", "Password123!", UserRole.CLAIMANT);
		String token = tokenFor(claimant);
		ClaimDetailResponse claim = submitClaim(
				token,
				ClaimType.PROPERTY,
				"XA",
				LocalDate.now(clock).minusDays(1),
				"Water pipe burst damaging kitchen cabinets.",
				"5000.00"
		);

		byte[] pdf = "%PDF-1.7 sample".getBytes(StandardCharsets.US_ASCII);
		for (int i = 1; i <= DocumentFileValidator.MAX_DOCUMENTS_PER_CLAIM; i++) {
			mockMvc.perform(multipart("/api/claims/{id}/documents", claim.id())
							.file(new MockMultipartFile("file", "doc-" + i + ".pdf", "application/pdf", pdf))
							.with(bearer(token)))
					.andExpect(status().isCreated());
		}

		// AC 9: 21st upload -> 409 DOCUMENT_LIMIT_REACHED
		mockMvc.perform(multipart("/api/claims/{id}/documents", claim.id())
						.file(new MockMultipartFile("file", "doc-21.pdf", "application/pdf", pdf))
						.with(bearer(token)))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("DOCUMENT_LIMIT_REACHED"));
	}
}
