package com.claimsplatform.claims.domain;

import com.claimsplatform.shared.error.InvalidStateTransitionException;
import com.claimsplatform.users.domain.UserRole;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Single source of truth for allowed claim lifecycle transitions (architecture.md §7, ADR-0011).
 * Role-specific overrides such as manager decision from INFORMATION_REQUESTED (OQ-01) are encoded here.
 */
public enum ClaimTransition {

	PICK_UP(
			ClaimStatus.UNDER_REVIEW,
			roleMap(UserRole.OFFICER, EnumSet.of(ClaimStatus.PENDING_ASSIGNMENT))
	),
	WITHDRAW(
			ClaimStatus.WITHDRAWN,
			roleMap(UserRole.CLAIMANT, EnumSet.of(ClaimStatus.PENDING_ASSIGNMENT))
	),
	RELEASE(
			ClaimStatus.PENDING_ASSIGNMENT,
			roleMap(UserRole.OFFICER, EnumSet.of(ClaimStatus.UNDER_REVIEW))
	),
	REQUEST_INFO(
			ClaimStatus.INFORMATION_REQUESTED,
			roleMap(UserRole.OFFICER, EnumSet.of(ClaimStatus.UNDER_REVIEW))
	),
	PROVIDE_INFO(
			ClaimStatus.UNDER_REVIEW,
			roleMap(UserRole.CLAIMANT, EnumSet.of(ClaimStatus.INFORMATION_REQUESTED))
	),
	APPROVE(
			ClaimStatus.APPROVED,
			roleMap(
					UserRole.OFFICER, EnumSet.of(ClaimStatus.UNDER_REVIEW),
					UserRole.MANAGER, EnumSet.of(ClaimStatus.UNDER_REVIEW, ClaimStatus.INFORMATION_REQUESTED)
			)
	),
	REJECT(
			ClaimStatus.REJECTED,
			roleMap(
					UserRole.OFFICER, EnumSet.of(ClaimStatus.UNDER_REVIEW),
					UserRole.MANAGER, EnumSet.of(ClaimStatus.UNDER_REVIEW, ClaimStatus.INFORMATION_REQUESTED)
			)
	),
	SETTLE(
			ClaimStatus.SETTLED,
			roleMap(UserRole.OFFICER, EnumSet.of(ClaimStatus.APPROVED))
	);

	private final ClaimStatus targetStatus;
	private final Map<UserRole, Set<ClaimStatus>> allowedFromByRole;
	private final Set<ClaimStatus> allAllowedFrom;

	ClaimTransition(ClaimStatus targetStatus, Map<UserRole, Set<ClaimStatus>> allowedFromByRole) {
		this.targetStatus = targetStatus;
		this.allowedFromByRole = allowedFromByRole;
		EnumSet<ClaimStatus> union = EnumSet.noneOf(ClaimStatus.class);
		for (Set<ClaimStatus> statuses : allowedFromByRole.values()) {
			union.addAll(statuses);
		}
		this.allAllowedFrom = Collections.unmodifiableSet(union);
	}

	public ClaimStatus targetStatus() {
		return targetStatus;
	}

	public Set<ClaimStatus> allowedFromStatuses() {
		return allAllowedFrom;
	}

	public Set<ClaimStatus> allowedFromStatuses(UserRole actorRole) {
		Objects.requireNonNull(actorRole, "actorRole must not be null");
		return allowedFromByRole.getOrDefault(actorRole, Set.of());
	}

	public boolean isAllowedFrom(ClaimStatus from) {
		Objects.requireNonNull(from, "from status must not be null");
		return allAllowedFrom.contains(from);
	}

	public boolean isAllowed(ClaimStatus from, UserRole actorRole) {
		Objects.requireNonNull(from, "from status must not be null");
		Objects.requireNonNull(actorRole, "actorRole must not be null");
		return allowedFromStatuses(actorRole).contains(from);
	}

	public ClaimStatus apply(ClaimStatus from) {
		if (!isAllowedFrom(from)) {
			throw new InvalidStateTransitionException(
					"Transition " + name() + " is not allowed from status " + from + "."
			);
		}
		return targetStatus;
	}

	public ClaimStatus apply(ClaimStatus from, UserRole actorRole) {
		if (!isAllowed(from, actorRole)) {
			throw new InvalidStateTransitionException(
					"Transition " + name() + " is not allowed from status " + from + " for role " + actorRole + "."
			);
		}
		return targetStatus;
	}

	private static Map<UserRole, Set<ClaimStatus>> roleMap(UserRole role, EnumSet<ClaimStatus> statuses) {
		EnumMap<UserRole, Set<ClaimStatus>> map = new EnumMap<>(UserRole.class);
		map.put(role, Collections.unmodifiableSet(statuses));
		return Collections.unmodifiableMap(map);
	}

	private static Map<UserRole, Set<ClaimStatus>> roleMap(
			UserRole role1,
			EnumSet<ClaimStatus> statuses1,
			UserRole role2,
			EnumSet<ClaimStatus> statuses2
	) {
		EnumMap<UserRole, Set<ClaimStatus>> map = new EnumMap<>(UserRole.class);
		map.put(role1, Collections.unmodifiableSet(statuses1));
		map.put(role2, Collections.unmodifiableSet(statuses2));
		return Collections.unmodifiableMap(map);
	}
}
