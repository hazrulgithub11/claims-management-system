package com.claimsplatform.claims.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.claims.infrastructure.ClaimRepository;
import com.claimsplatform.shared.error.ClaimAlreadyAssignedException;
import com.claimsplatform.shared.error.InvalidStateTransitionException;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class ClaimLifecycleServiceIT extends AbstractIntegrationTest {

	@Autowired
	private ClaimLifecycleService lifecycleService;

	@Autowired
	private ClaimRepository claimRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void cleanUp() {
		jdbcTemplate.execute("TRUNCATE TABLE audit_log, claims, users RESTART IDENTITY CASCADE");
	}

	@Test
	void sequenceAndAtomicLifecycleQueriesWorkAgainstPostgres() {
		long seq1 = lifecycleService.nextClaimReferenceNumber();
		long seq2 = lifecycleService.nextClaimReferenceNumber();
		assertThat(seq2).isGreaterThan(seq1);

		User claimant = createUser("Claimant", "c@example.test", "Password123!", UserRole.CLAIMANT);
		User officer1 = createUser("Officer 1", "o1@example.test", "Password123!", UserRole.OFFICER);
		User officer2 = createUser("Officer 2", "o2@example.test", "Password123!", UserRole.OFFICER);

		Claim saved = claimRepository.saveAndFlush(new Claim(
				"CLM-2026-" + String.format("%06d", seq1),
				claimant.getId(),
				ClaimType.MOTOR,
				"XA",
				"USD",
				LocalDate.of(2026, 11, 20),
				"Bumper damage at intersection.",
				new BigDecimal("4500.00"),
				Instant.now()
		));

		Claim picked = lifecycleService.pickUpAtomically(saved.getId(), officer1.getId());
		assertThat(picked.getStatus()).isEqualTo(ClaimStatus.UNDER_REVIEW);
		assertThat(picked.getCurrentOfficerId()).isEqualTo(officer1.getId());
		assertThat(picked.getVersion()).isEqualTo(1L);
		assertThat(lifecycleService.countActiveClaimsForOfficer(officer1.getId())).isEqualTo(1L);

		// Second pickup fails with 409 CLAIM_ALREADY_ASSIGNED
		assertThatThrownBy(() -> lifecycleService.pickUpAtomically(saved.getId(), officer2.getId()))
				.isInstanceOf(ClaimAlreadyAssignedException.class);

		// Reassign moves claim atomically to officer2 keeping UNDER_REVIEW
		Claim reassigned = lifecycleService.reassignAtomically(saved.getId(), officer1.getId(), officer2.getId());
		assertThat(reassigned.getCurrentOfficerId()).isEqualTo(officer2.getId());
		assertThat(reassigned.getStatus()).isEqualTo(ClaimStatus.UNDER_REVIEW);

		// Release returns claim to PENDING_ASSIGNMENT, allowing claimant withdrawal
		Claim released = lifecycleService.release(saved.getId());
		assertThat(released.getStatus()).isEqualTo(ClaimStatus.PENDING_ASSIGNMENT);
		assertThat(released.getCurrentOfficerId()).isNull();

		Claim withdrawn = lifecycleService.withdrawAtomically(saved.getId(), claimant.getId(), "Resolved privately");
		assertThat(withdrawn.getStatus()).isEqualTo(ClaimStatus.WITHDRAWN);
		assertThat(withdrawn.getWithdrawalReason()).isEqualTo("Resolved privately");

		// Pickup on WITHDRAWN fails with INVALID_STATE_TRANSITION (not CLAIM_ALREADY_ASSIGNED)
		assertThatThrownBy(() -> lifecycleService.pickUpAtomically(saved.getId(), officer1.getId()))
				.isInstanceOf(InvalidStateTransitionException.class);
	}
}
