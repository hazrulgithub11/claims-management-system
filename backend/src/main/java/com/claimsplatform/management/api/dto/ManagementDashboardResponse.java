package com.claimsplatform.management.api.dto;

import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Real-time management dashboard summary response (feature-specs/management-dashboard.md §6).
 */
public record ManagementDashboardResponse(
		Instant generatedAt,
		Map<ClaimStatus, Long> countsByStatus,
		long openClaims,
		Instant oldestPendingSubmittedAt,
		Map<ClaimType, Long> countsByType,
		List<LiabilitySummaryItemResponse> liabilitySummary
) {
}
