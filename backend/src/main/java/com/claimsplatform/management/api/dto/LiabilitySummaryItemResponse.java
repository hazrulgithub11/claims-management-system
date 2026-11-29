package com.claimsplatform.management.api.dto;

/**
 * Per-currency outstanding exposure summary embedded in the management dashboard response.
 */
public record LiabilitySummaryItemResponse(
		String currency,
		String outstandingExposure
) {
}
