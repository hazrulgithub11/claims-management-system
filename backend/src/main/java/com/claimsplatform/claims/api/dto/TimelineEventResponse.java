package com.claimsplatform.claims.api.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Single chronological event in a claim's audit-backed timeline (feature-specs/audit-log.md §6).
 */
public record TimelineEventResponse(
		Long id,
		String action,
		Instant at,
		TimelineActorResponse actor,
		String summary,
		Map<String, Object> details
) {
}
