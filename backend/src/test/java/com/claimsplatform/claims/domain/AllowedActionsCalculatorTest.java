package com.claimsplatform.claims.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AllowedActionsCalculatorTest {

	private static final Instant T0 = Instant.parse("2026-11-29T08:00:00Z");
	private static final Instant T1 = Instant.parse("2026-11-29T09:00:00Z");

	private static final CurrentUser OWNER_CLAIMANT = new CurrentUser(10L, "c1@example.test", "Claimant 1", UserRole.CLAIMANT);
	private static final CurrentUser OTHER_CLAIMANT = new CurrentUser(11L, "c2@example.test", "Claimant 2", UserRole.CLAIMANT);
	private static final CurrentUser ASSIGNED_OFFICER = new CurrentUser(20L, "o1@example.test", "Officer 1", UserRole.OFFICER);
	private static final CurrentUser OTHER_OFFICER = new CurrentUser(21L, "o2@example.test", "Officer 2", UserRole.OFFICER);
	private static final CurrentUser MANAGER = new CurrentUser(30L, "m1@example.test", "Manager", UserRole.MANAGER);

	@Test
	void computesAllowedActionsForPendingAssignmentClaim() {
		Claim claim = newClaim();

		assertThat(AllowedActionsCalculator.compute(claim, OWNER_CLAIMANT))
				.containsExactly("WITHDRAW", "UPLOAD_DOCUMENT");
		assertThat(AllowedActionsCalculator.compute(claim, OTHER_CLAIMANT)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(claim, ASSIGNED_OFFICER)).containsExactly("ASSIGN");
		assertThat(AllowedActionsCalculator.compute(claim, OTHER_OFFICER)).containsExactly("ASSIGN");
		assertThat(AllowedActionsCalculator.compute(claim, MANAGER)).isEmpty();
	}

	@Test
	void computesAllowedActionsForUnderReviewClaim() {
		Claim claim = newClaim();
		claim.assignTo(ASSIGNED_OFFICER.id(), T1);

		assertThat(AllowedActionsCalculator.compute(claim, OWNER_CLAIMANT))
				.containsExactly("UPLOAD_DOCUMENT");
		assertThat(AllowedActionsCalculator.compute(claim, OTHER_CLAIMANT)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(claim, ASSIGNED_OFFICER))
				.containsExactly("REQUEST_INFORMATION", "APPROVE", "REJECT", "RELEASE");
		assertThat(AllowedActionsCalculator.compute(claim, OTHER_OFFICER)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(claim, MANAGER))
				.containsExactly("APPROVE", "REJECT", "REASSIGN");
	}

	@Test
	void computesAllowedActionsForInformationRequestedClaim() {
		Claim claim = newClaim();
		claim.assignTo(ASSIGNED_OFFICER.id(), T1);
		claim.requestInformation(T1);

		assertThat(AllowedActionsCalculator.compute(claim, OWNER_CLAIMANT))
				.containsExactly("RESPOND_INFORMATION", "UPLOAD_DOCUMENT");
		assertThat(AllowedActionsCalculator.compute(claim, ASSIGNED_OFFICER)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(claim, OTHER_OFFICER)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(claim, MANAGER))
				.containsExactly("APPROVE", "REJECT", "REASSIGN");
	}

	@Test
	void computesAllowedActionsForApprovedAndTerminalClaims() {
		Claim approved = newClaim();
		approved.assignTo(ASSIGNED_OFFICER.id(), T1);
		approved.approve(new BigDecimal("3800.00"), UserRole.OFFICER, T1);

		assertThat(AllowedActionsCalculator.compute(approved, OWNER_CLAIMANT)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(approved, ASSIGNED_OFFICER)).containsExactly("SETTLE");
		assertThat(AllowedActionsCalculator.compute(approved, OTHER_OFFICER)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(approved, MANAGER)).isEmpty();

		approved.settle(ASSIGNED_OFFICER.id(), T1);
		assertThat(AllowedActionsCalculator.compute(approved, OWNER_CLAIMANT)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(approved, ASSIGNED_OFFICER)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(approved, MANAGER)).isEmpty();

		Claim rejected = newClaim();
		rejected.assignTo(ASSIGNED_OFFICER.id(), T1);
		rejected.reject(UserRole.OFFICER, T1);
		assertThat(AllowedActionsCalculator.compute(rejected, OWNER_CLAIMANT)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(rejected, ASSIGNED_OFFICER)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(rejected, MANAGER)).isEmpty();

		Claim withdrawn = newClaim();
		withdrawn.withdraw("Changed my mind", T1);
		assertThat(AllowedActionsCalculator.compute(withdrawn, OWNER_CLAIMANT)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(withdrawn, ASSIGNED_OFFICER)).isEmpty();
		assertThat(AllowedActionsCalculator.compute(withdrawn, MANAGER)).isEmpty();
	}

	private Claim newClaim() {
		return new Claim(
				"CLM-2026-000042",
				OWNER_CLAIMANT.id(),
				ClaimType.MOTOR,
				"XA",
				"USD",
				LocalDate.of(2026, 11, 20),
				"Rear-ended at traffic lights.",
				new BigDecimal("4500.00"),
				T0
		);
	}
}
