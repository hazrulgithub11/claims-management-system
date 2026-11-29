package com.claimsplatform.documents.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.claims.application.ClaimService;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.documents.infrastructure.ClaimDocumentRepository;
import com.claimsplatform.documents.infrastructure.DocumentStorage;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import com.claimsplatform.users.application.UserService;
import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

class DocumentServiceTest {

	@Test
	void deletesStoredFileWhenDatabaseInsertFails() {
		ClaimLifecycleService lifecycleService = mock(ClaimLifecycleService.class);
		ClaimService claimService = mock(ClaimService.class);
		ClaimDocumentRepository documentRepository = mock(ClaimDocumentRepository.class);
		DocumentStorage documentStorage = mock(DocumentStorage.class);
		UserService userService = mock(UserService.class);
		AuditService auditService = mock(AuditService.class);
		CurrentUserProvider currentUserProvider = mock(CurrentUserProvider.class);
		Clock fixedClock = Clock.fixed(Instant.parse("2026-11-29T10:00:00Z"), ZoneOffset.UTC);

		DocumentService service = new DocumentService(
				lifecycleService,
				claimService,
				documentRepository,
				documentStorage,
				userService,
				auditService,
				currentUserProvider,
				fixedClock
		);

		CurrentUser claimant = new CurrentUser(7L, "aisha@example.test", "Aisha Rahman", UserRole.CLAIMANT);
		when(currentUserProvider.requireCurrentUser()).thenReturn(claimant);

		Claim claim = new Claim(
				"CLM-2026-000001",
				7L,
				ClaimType.MOTOR,
				"XA",
				"USD",
				LocalDate.of(2026, 11, 20),
				"Rear-ended at traffic lights.",
				new BigDecimal("4500.00"),
				Instant.now(fixedClock)
		);
		ReflectionTestUtils.setField(claim, "id", 42L);
		when(lifecycleService.getRequiredById(42L)).thenReturn(claim);
		when(documentRepository.countByClaimId(42L)).thenReturn(0L);
		when(documentStorage.store(eq(42L), eq("pdf"), any())).thenReturn("42/fake-uuid.pdf");
		when(documentRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("simulated db error"));

		MockMultipartFile file = new MockMultipartFile(
				"file",
				"report.pdf",
				"application/pdf",
				"%PDF-1.7 body".getBytes(StandardCharsets.US_ASCII)
		);

		assertThatThrownBy(() -> service.uploadDocument(42L, file))
				.isInstanceOf(DataIntegrityViolationException.class);

		verify(documentStorage).delete("42/fake-uuid.pdf");
	}
}
