package com.claimsplatform.audit.domain;

/**
 * Canonical audit action names (single source: feature-specs/audit-log.md §3).
 */
public enum AuditAction {
	USER_REGISTERED,
	CLAIM_SUBMITTED,
	DOCUMENT_UPLOADED,
	CLAIM_ASSIGNED,
	CLAIM_RELEASED,
	CLAIM_REASSIGNED,
	INFORMATION_REQUESTED,
	INFORMATION_PROVIDED,
	CLAIM_APPROVED,
	CLAIM_REJECTED,
	CLAIM_SETTLED,
	CLAIM_WITHDRAWN
}
