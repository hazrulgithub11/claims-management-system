package com.claimsplatform.assignments.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.claimsplatform.assignments.infrastructure.ClaimAssignmentRepository;
import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.claims.application.ClaimService;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.shared.error.ClaimAlreadyAssignedException;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import com.claimsplatform.users.application.UserService;
import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

class AssignmentServiceTest {

	@Test
	void partialUniqueIndexViolationOnPickupMapsToClaimAlreadyAssigned() {
		ClaimService claimService = mock(ClaimService.class);
		ClaimLifecycleService lifecycleService = mock(ClaimLifecycleService.class);
		ClaimAssignmentRepository assignmentRepository = mock(ClaimAssignmentRepository.class);
		AuditService auditService = mock(AuditService.class);
		CurrentUserProvider currentUserProvider = mock(CurrentUserProvider.class);
		Clock fixedClock = Clock.fixed(Instant.parse("2026-11-29T12:00:00Z"), ZoneOffset.UTC);

		AssignmentService service = new AssignmentService(
				claimService,
				lifecycleService,
				assignmentRepository,
				mock(UserService.class),
				auditService,
				currentUserProvider,
				fixedClock
		);

		CurrentUser officer = new CurrentUser(5L, "officer@example.test", "Officer", UserRole.OFFICER);
		when(currentUserProvider.requireCurrentUser()).thenReturn(officer);

		Claim assignedClaim = new Claim(
				"CLM-2026-000001",
				1L,
				ClaimType.MOTOR,
				"XA",
				"USD",
				LocalDate.of(2026, 11, 20),
				"Description text for test.",
				new BigDecimal("1000.00"),
				fixedClock.instant()
		);
		ReflectionTestUtils.setField(assignedClaim, "id", 42L);
		assignedClaim.assignTo(5L, fixedClock.instant());
		when(lifecycleService.pickUpAtomically(42L, 5L)).thenReturn(assignedClaim);
		when(assignmentRepository.saveAndFlush(any()))
				.thenThrow(new DataIntegrityViolationException("uq_claim_assignments_claim_id_active"));

		assertThatThrownBy(() -> service.pickUpClaim(42L))
				.isInstanceOf(ClaimAlreadyAssignedException.class)
				.satisfies(ex -> org.assertj.core.api.Assertions.assertThat(((ClaimAlreadyAssignedException) ex).getCode())
						.isEqualTo("CLAIM_ALREADY_ASSIGNED"));
	}
}
