package com.claimsplatform.management.api.dto;

import java.math.BigDecimal;

/**
 * Team-wide performance summary across all decision makers in a reporting window (reporting spec §6).
 */
public record TeamPerformanceSummaryResponse(
		long processed,
		long approvals,
		long rejections,
		long settled,
		BigDecimal avgHandlingHours,
		BigDecimal avgTimeToDecisionHours
) {
}
