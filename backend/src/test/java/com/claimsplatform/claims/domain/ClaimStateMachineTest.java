package com.claimsplatform.claims.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.claimsplatform.shared.error.InvalidStateTransitionException;
import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;

/**
 * Mandatory Test #10 (unit coverage): exhaustively verifies EVERY (ClaimStatus x ClaimTransition x UserRole)
 * combination and all Claim domain mutation invariants without booting a Spring context.
 */
class ClaimStateMachineTest {

	private static final Instant T0 = Instant.parse("2026-11-29T08:00:00Z");
	private static final Instant T1 = Instant.parse("2026-11-29T09:00:00Z");
	private static final Instant T2 = Instant.parse("2026-11-29T10:00:00Z");
	private static final Instant T3 = Instant.parse("2026-11-29T11:00:00Z");

	private record TransitionKey(ClaimStatus from, ClaimTransition transition, UserRole role) {
	}

	private record StatePairKey(ClaimStatus from, ClaimTransition transition) {
	}

	private static final Map<TransitionKey, ClaimStatus> EXPECTED_ROLE_TRANSITIONS = Map.ofEntries(
			Map.entry(new TransitionKey(ClaimStatus.PENDING_ASSIGNMENT, ClaimTransition.PICK_UP, UserRole.OFFICER), ClaimStatus.UNDER_REVIEW),
			Map.entry(new TransitionKey(ClaimStatus.PENDING_ASSIGNMENT, ClaimTransition.WITHDRAW, UserRole.CLAIMANT), ClaimStatus.WITHDRAWN),
			Map.entry(new TransitionKey(ClaimStatus.UNDER_REVIEW, ClaimTransition.RELEASE, UserRole.OFFICER), ClaimStatus.PENDING_ASSIGNMENT),
			Map.entry(new TransitionKey(ClaimStatus.UNDER_REVIEW, ClaimTransition.REQUEST_INFO, UserRole.OFFICER), ClaimStatus.INFORMATION_REQUESTED),
			Map.entry(new TransitionKey(ClaimStatus.INFORMATION_REQUESTED, ClaimTransition.PROVIDE_INFO, UserRole.CLAIMANT), ClaimStatus.UNDER_REVIEW),
			Map.entry(new TransitionKey(ClaimStatus.UNDER_REVIEW, ClaimTransition.APPROVE, UserRole.OFFICER), ClaimStatus.APPROVED),
			Map.entry(new TransitionKey(ClaimStatus.UNDER_REVIEW, ClaimTransition.APPROVE, UserRole.MANAGER), ClaimStatus.APPROVED),
			Map.entry(new TransitionKey(ClaimStatus.INFORMATION_REQUESTED, ClaimTransition.APPROVE, UserRole.MANAGER), ClaimStatus.APPROVED),
			Map.entry(new TransitionKey(ClaimStatus.UNDER_REVIEW, ClaimTransition.REJECT, UserRole.OFFICER), ClaimStatus.REJECTED),
			Map.entry(new TransitionKey(ClaimStatus.UNDER_REVIEW, ClaimTransition.REJECT, UserRole.MANAGER), ClaimStatus.REJECTED),
			Map.entry(new TransitionKey(ClaimStatus.INFORMATION_REQUESTED, ClaimTransition.REJECT, UserRole.MANAGER), ClaimStatus.REJECTED),
			Map.entry(new TransitionKey(ClaimStatus.APPROVED, ClaimTransition.SETTLE, UserRole.OFFICER), ClaimStatus.SETTLED)
	);

	private static final Map<StatePairKey, ClaimStatus> EXPECTED_STATE_TRANSITIONS = Map.ofEntries(
			Map.entry(new StatePairKey(ClaimStatus.PENDING_ASSIGNMENT, ClaimTransition.PICK_UP), ClaimStatus.UNDER_REVIEW),
			Map.entry(new StatePairKey(ClaimStatus.PENDING_ASSIGNMENT, ClaimTransition.WITHDRAW), ClaimStatus.WITHDRAWN),
			Map.entry(new StatePairKey(ClaimStatus.UNDER_REVIEW, ClaimTransition.RELEASE), ClaimStatus.PENDING_ASSIGNMENT),
			Map.entry(new StatePairKey(ClaimStatus.UNDER_REVIEW, ClaimTransition.REQUEST_INFO), ClaimStatus.INFORMATION_REQUESTED),
			Map.entry(new StatePairKey(ClaimStatus.INFORMATION_REQUESTED, ClaimTransition.PROVIDE_INFO), ClaimStatus.UNDER_REVIEW),
			Map.entry(new StatePairKey(ClaimStatus.UNDER_REVIEW, ClaimTransition.APPROVE), ClaimStatus.APPROVED),
			Map.entry(new StatePairKey(ClaimStatus.INFORMATION_REQUESTED, ClaimTransition.APPROVE), ClaimStatus.APPROVED),
			Map.entry(new StatePairKey(ClaimStatus.UNDER_REVIEW, ClaimTransition.REJECT), ClaimStatus.REJECTED),
			Map.entry(new StatePairKey(ClaimStatus.INFORMATION_REQUESTED, ClaimTransition.REJECT), ClaimStatus.REJECTED),
			Map.entry(new StatePairKey(ClaimStatus.APPROVED, ClaimTransition.SETTLE), ClaimStatus.SETTLED)
	);

	static Stream<Arguments> allStatusTransitionRoleTriples() {
		Stream.Builder<Arguments> builder = Stream.builder();
		for (ClaimStatus status : ClaimStatus.values()) {
			for (ClaimTransition transition : ClaimTransition.values()) {
				for (UserRole role : UserRole.values()) {
					builder.add(Arguments.of(status, transition, role));
				}
			}
		}
		return builder.build();
	}

	static Stream<Arguments> allStatusTransitionPairs() {
		Stream.Builder<Arguments> builder = Stream.builder();
		for (ClaimStatus status : ClaimStatus.values()) {
			for (ClaimTransition transition : ClaimTransition.values()) {
				builder.add(Arguments.of(status, transition));
			}
		}
		return builder.build();
	}

	@ParameterizedTest(name = "{0} + {1} as {2}")
	@MethodSource("allStatusTransitionRoleTriples")
	void exhaustiveRoleAwareTransitionMatrix(ClaimStatus from, ClaimTransition transition, UserRole role) {
		ClaimStatus expectedTarget = EXPECTED_ROLE_TRANSITIONS.get(new TransitionKey(from, transition, role));
		Claim claim = claimInStatus(from);

		if (expectedTarget != null) {
			assertThat(transition.isAllowed(from, role)).isTrue();
			ClaimStatus actualTarget = claim.apply(transition, role, T3);
			assertThat(actualTarget).isEqualTo(expectedTarget);
			assertThat(claim.getStatus()).isEqualTo(expectedTarget);
			assertThat(claim.getUpdatedAt()).isEqualTo(T3);
		} else {
			assertThat(transition.isAllowed(from, role)).isFalse();
			assertThatThrownBy(() -> claim.apply(transition, role, T3))
					.isInstanceOf(InvalidStateTransitionException.class)
					.satisfies(ex -> {
						InvalidStateTransitionException ite = (InvalidStateTransitionException) ex;
						assertThat(ite.getStatus()).isEqualTo(HttpStatus.CONFLICT);
						assertThat(ite.getCode()).isEqualTo("INVALID_STATE_TRANSITION");
					});
			assertThat(claim.getStatus()).isEqualTo(from);
		}
	}

	@ParameterizedTest(name = "{0} + {1} (state-only)")
	@MethodSource("allStatusTransitionPairs")
	void exhaustiveStateOnlyTransitionMatrix(ClaimStatus from, ClaimTransition transition) {
		ClaimStatus expectedTarget = EXPECTED_STATE_TRANSITIONS.get(new StatePairKey(from, transition));
		Claim claim = claimInStatus(from);

		if (expectedTarget != null) {
			assertThat(transition.isAllowedFrom(from)).isTrue();
			assertThat(claim.apply(transition, T3)).isEqualTo(expectedTarget);
			assertThat(claim.getStatus()).isEqualTo(expectedTarget);
		} else {
			assertThat(transition.isAllowedFrom(from)).isFalse();
			assertThatThrownBy(() -> claim.apply(transition, T3))
					.isInstanceOf(InvalidStateTransitionException.class);
			assertThat(claim.getStatus()).isEqualTo(from);
		}
	}

	@Test
	void terminalStatusClassificationMatchesLifecycleSpec() {
		assertThat(claimInStatus(ClaimStatus.PENDING_ASSIGNMENT).isTerminal()).isFalse();
		assertThat(claimInStatus(ClaimStatus.UNDER_REVIEW).isTerminal()).isFalse();
		assertThat(claimInStatus(ClaimStatus.INFORMATION_REQUESTED).isTerminal()).isFalse();
		assertThat(claimInStatus(ClaimStatus.APPROVED).isTerminal()).isFalse();
		assertThat(claimInStatus(ClaimStatus.REJECTED).isTerminal()).isTrue();
		assertThat(claimInStatus(ClaimStatus.SETTLED).isTerminal()).isTrue();
		assertThat(claimInStatus(ClaimStatus.WITHDRAWN).isTerminal()).isTrue();
	}

	@Test
	void domainMutationMethodsMaintainFieldsAndEnforceInvariants() {
		// Happy lifecycle: submit -> assign -> release -> assign -> requestInfo -> provideInfo -> approve -> settle
		Claim claim = newClaim();
		assertThat(claim.getStatus()).isEqualTo(ClaimStatus.PENDING_ASSIGNMENT);
		assertThat(claim.getCurrentOfficerId()).isNull();

		claim.assignTo(20L, T1);
		assertThat(claim.getStatus()).isEqualTo(ClaimStatus.UNDER_REVIEW);
		assertThat(claim.getCurrentOfficerId()).isEqualTo(20L);

		claim.release(T2);
		assertThat(claim.getStatus()).isEqualTo(ClaimStatus.PENDING_ASSIGNMENT);
		assertThat(claim.getCurrentOfficerId()).isNull();

		claim.assignTo(21L, T2);
		claim.requestInformation(T2);
		assertThat(claim.getStatus()).isEqualTo(ClaimStatus.INFORMATION_REQUESTED);

		// OQ-03: officer cannot release while INFORMATION_REQUESTED
		assertThatThrownBy(() -> claim.release(T3))
				.isInstanceOf(InvalidStateTransitionException.class);
		// OQ-01: officer cannot approve or reject while INFORMATION_REQUESTED
		assertThatThrownBy(() -> claim.approve(new BigDecimal("1000.00"), UserRole.OFFICER, T3))
				.isInstanceOf(InvalidStateTransitionException.class);
		assertThatThrownBy(() -> claim.reject(UserRole.OFFICER, T3))
				.isInstanceOf(InvalidStateTransitionException.class);

		claim.provideInformation(T2);
		assertThat(claim.getStatus()).isEqualTo(ClaimStatus.UNDER_REVIEW);

		// Approve requires amount > 0 and stores scale 2
		assertThatThrownBy(() -> claim.approve(BigDecimal.ZERO, UserRole.OFFICER, T3))
				.isInstanceOf(IllegalArgumentException.class);
		claim.approve(new BigDecimal("3800.5"), UserRole.OFFICER, T2);
		assertThat(claim.getStatus()).isEqualTo(ClaimStatus.APPROVED);
		assertThat(claim.getSettlementAmount()).isEqualByComparingTo("3800.50");

		// OQ-02: settle marks SETTLED with actor & timestamp and does not change settlementAmount
		claim.settle(21L, T3);
		assertThat(claim.getStatus()).isEqualTo(ClaimStatus.SETTLED);
		assertThat(claim.getSettledBy()).isEqualTo(21L);
		assertThat(claim.getSettledAt()).isEqualTo(T3);
		assertThat(claim.getSettlementAmount()).isEqualByComparingTo("3800.50");
	}

	@Test
	void managerOverrideApprovesOrRejectsFromInformationRequestedAndReassignsOnlyActiveReviewStatuses() {
		Claim infoClaim1 = claimInStatus(ClaimStatus.INFORMATION_REQUESTED);
		infoClaim1.approve(new BigDecimal("2500.00"), UserRole.MANAGER, T3);
		assertThat(infoClaim1.getStatus()).isEqualTo(ClaimStatus.APPROVED);
		assertThat(infoClaim1.getSettlementAmount()).isEqualByComparingTo("2500.00");

		Claim infoClaim2 = claimInStatus(ClaimStatus.INFORMATION_REQUESTED);
		infoClaim2.reject(UserRole.MANAGER, T3);
		assertThat(infoClaim2.getStatus()).isEqualTo(ClaimStatus.REJECTED);
		assertThat(infoClaim2.getCurrentOfficerId()).isEqualTo(20L);

		// Reassignment allowed in UNDER_REVIEW and INFORMATION_REQUESTED; disallowed in all other 5 statuses
		for (ClaimStatus status : ClaimStatus.values()) {
			Claim candidate = claimInStatus(status);
			if (status == ClaimStatus.UNDER_REVIEW || status == ClaimStatus.INFORMATION_REQUESTED) {
				candidate.reassignTo(99L, T3);
				assertThat(candidate.getStatus()).isEqualTo(status);
				assertThat(candidate.getCurrentOfficerId()).isEqualTo(99L);
			} else {
				assertThatThrownBy(() -> candidate.reassignTo(99L, T3))
						.isInstanceOf(InvalidStateTransitionException.class);
			}
		}
	}

	@Test
	void releasedClaimCanBeWithdrawnByClaimantWithReason() {
		Claim claim = newClaim();
		claim.assignTo(20L, T1);
		claim.release(T2);

		claim.withdraw("  Repaired privately; no longer claiming.  ", T3);
		assertThat(claim.getStatus()).isEqualTo(ClaimStatus.WITHDRAWN);
		assertThat(claim.getWithdrawalReason()).isEqualTo("Repaired privately; no longer claiming.");
		assertThat(claim.getWithdrawnAt()).isEqualTo(T3);
	}

	private Claim newClaim() {
		return new Claim(
				"CLM-2026-000001",
				10L,
				ClaimType.MOTOR,
				"XA",
				"USD",
				LocalDate.of(2026, 11, 20),
				"Rear-ended at traffic lights.",
				new BigDecimal("4500.00"),
				T0
		);
	}

	private Claim claimInStatus(ClaimStatus target) {
		Claim claim = newClaim();
		switch (target) {
			case PENDING_ASSIGNMENT -> {
				return claim;
			}
			case UNDER_REVIEW -> {
				claim.assignTo(20L, T1);
				return claim;
			}
			case INFORMATION_REQUESTED -> {
				claim.assignTo(20L, T1);
				claim.requestInformation(T2);
				return claim;
			}
			case APPROVED -> {
				claim.assignTo(20L, T1);
				claim.approve(new BigDecimal("3500.00"), UserRole.OFFICER, T2);
				return claim;
			}
			case REJECTED -> {
				claim.assignTo(20L, T1);
				claim.reject(UserRole.OFFICER, T2);
				return claim;
			}
			case SETTLED -> {
				claim.assignTo(20L, T1);
				claim.approve(new BigDecimal("3500.00"), UserRole.OFFICER, T2);
				claim.settle(20L, T2);
				return claim;
			}
			case WITHDRAWN -> {
				claim.withdraw("No longer claiming", T1);
				return claim;
			}
		}
		throw new AssertionError("Unhandled status: " + target);
	}
}
