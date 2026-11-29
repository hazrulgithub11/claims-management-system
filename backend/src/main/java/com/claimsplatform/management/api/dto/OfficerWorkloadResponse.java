package com.claimsplatform.management.api.dto;

/**
 * Active workload counts for a single active claims officer (feature-specs/management-dashboard.md §6).
 */
public record OfficerWorkloadResponse(
		Long officerId,
		String officerName,
		long underReview,
		long informationRequested,
		long approvedAwaitingSettlement,
		long totalActive
) {
}
