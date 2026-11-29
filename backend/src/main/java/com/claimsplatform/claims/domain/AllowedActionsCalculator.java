package com.claimsplatform.claims.domain;

import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.users.domain.UserRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Computes the UI action names the current user is allowed to perform on a claim based on
 * the domain transition table ({@link ClaimTransition}), role, and resource ownership.
 */
public final class AllowedActionsCalculator {

	public static final String ASSIGN = "ASSIGN";
	public static final String WITHDRAW = "WITHDRAW";
	public static final String UPLOAD_DOCUMENT = "UPLOAD_DOCUMENT";
	public static final String REQUEST_INFORMATION = "REQUEST_INFORMATION";
	public static final String RESPOND_INFORMATION = "RESPOND_INFORMATION";
	public static final String APPROVE = "APPROVE";
	public static final String REJECT = "REJECT";
	public static final String RELEASE = "RELEASE";
	public static final String REASSIGN = "REASSIGN";
	public static final String SETTLE = "SETTLE";

	private AllowedActionsCalculator() {
	}

	public static List<String> compute(Claim claim, CurrentUser actor) {
		Objects.requireNonNull(claim, "claim must not be null");
		Objects.requireNonNull(actor, "actor must not be null");

		ClaimStatus status = claim.getStatus();
		UserRole role = actor.role();
		List<String> actions = new ArrayList<>();

		if (role == UserRole.CLAIMANT) {
			if (!Objects.equals(claim.getClaimantId(), actor.id())) {
				return List.of();
			}
			if (ClaimTransition.WITHDRAW.isAllowed(status, role)) {
				actions.add(WITHDRAW);
			}
			if (ClaimTransition.PROVIDE_INFO.isAllowed(status, role)) {
				actions.add(RESPOND_INFORMATION);
			}
			if (status.allowsDocumentUpload()) {
				actions.add(UPLOAD_DOCUMENT);
			}
			return List.copyOf(actions);
		}

		if (role == UserRole.OFFICER) {
			if (ClaimTransition.PICK_UP.isAllowed(status, role)) {
				actions.add(ASSIGN);
				return List.copyOf(actions);
			}
			boolean isAssignedOfficer = Objects.equals(claim.getCurrentOfficerId(), actor.id());
			if (!isAssignedOfficer) {
				return List.of();
			}
			if (ClaimTransition.REQUEST_INFO.isAllowed(status, role)) {
				actions.add(REQUEST_INFORMATION);
			}
			if (ClaimTransition.APPROVE.isAllowed(status, role)) {
				actions.add(APPROVE);
			}
			if (ClaimTransition.REJECT.isAllowed(status, role)) {
				actions.add(REJECT);
			}
			if (ClaimTransition.RELEASE.isAllowed(status, role)) {
				actions.add(RELEASE);
			}
			if (ClaimTransition.SETTLE.isAllowed(status, role)) {
				actions.add(SETTLE);
			}
			return List.copyOf(actions);
		}

		if (role == UserRole.MANAGER) {
			if (ClaimTransition.APPROVE.isAllowed(status, role)) {
				actions.add(APPROVE);
			}
			if (ClaimTransition.REJECT.isAllowed(status, role)) {
				actions.add(REJECT);
			}
			if (status.allowsReassignment()) {
				actions.add(REASSIGN);
			}
			return List.copyOf(actions);
		}

		return List.of();
	}
}
