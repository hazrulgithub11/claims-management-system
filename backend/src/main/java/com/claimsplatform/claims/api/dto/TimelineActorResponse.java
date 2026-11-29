package com.claimsplatform.claims.api.dto;

/**
 * Actor block inside a claim timeline event (feature-specs/audit-log.md §6, OQ-10).
 */
public record TimelineActorResponse(
		Long id,
		String name,
		String role
) {
}
