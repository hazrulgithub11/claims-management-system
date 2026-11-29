package com.claimsplatform.management.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Real-time liability exposure response per currency with optional breakdown (reporting spec §6).
 */
public record LiabilityExposureResponse(
		Instant generatedAt,
		List<LiabilityCurrencyTotalResponse> totals,
		List<LiabilityBreakdownRowResponse> breakdown
) {
}
