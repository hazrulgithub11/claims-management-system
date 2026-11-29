package com.claimsplatform.management.api.dto;

/**
 * Grouped (by market or claimType) per-currency liability exposure row (reporting spec §6).
 */
public record LiabilityBreakdownRowResponse(
		String group,
		String currency,
		String openEstimatedExposure,
		String approvedNotSettled,
		String outstandingExposure,
		String totalApprovedSettlement,
		String totalSettled
) {
}
