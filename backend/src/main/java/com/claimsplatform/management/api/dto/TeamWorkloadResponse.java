package com.claimsplatform.management.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Team workload summary including queue size and per-officer active counts (feature-specs/management-dashboard.md §6).
 */
public record TeamWorkloadResponse(
		Instant generatedAt,
		long pendingAssignment,
		List<OfficerWorkloadResponse> officers
) {
}
