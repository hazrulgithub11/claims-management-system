package com.claimsplatform.claims.domain;

public enum ClaimStatus {
	PENDING_ASSIGNMENT,
	UNDER_REVIEW,
	INFORMATION_REQUESTED,
	APPROVED,
	REJECTED,
	SETTLED,
	WITHDRAWN;

	public boolean isTerminal() {
		return this == WITHDRAWN || this == REJECTED || this == SETTLED;
	}

	public boolean allowsDocumentUpload() {
		return this == PENDING_ASSIGNMENT || this == UNDER_REVIEW || this == INFORMATION_REQUESTED;
	}

	public boolean allowsReassignment() {
		return this == UNDER_REVIEW || this == INFORMATION_REQUESTED;
	}
}
