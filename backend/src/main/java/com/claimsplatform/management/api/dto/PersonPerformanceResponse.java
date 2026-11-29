package com.claimsplatform.management.api.dto;

import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;

/**
 * Individual staff member performance metrics in a reporting window (reporting spec §6, OQ-13).
 */
public record PersonPerformanceResponse(
		Long userId,
		String name,
		UserRole role,
		long processed,
		long approvals,
		long rejections,
		long settled,
		long releases,
		BigDecimal avgHandlingHours,
		BigDecimal avgTimeToDecisionHours
) {
}
