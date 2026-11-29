package com.claimsplatform.management.api.dto;

/**
 * Per-currency liability exposure totals (feature-specs/reporting-and-liability-exposure.md §6, OQ-06, OQ-14).
 */
public record LiabilityCurrencyTotalResponse(
		String currency,
		String openEstimatedExposure,
		String approvedNotSettled,
		String outstandingExposure,
		String totalApprovedSettlement,
		String totalSettled,
		long openClaimCount,
		long approvedNotSettledCount
) {
}
