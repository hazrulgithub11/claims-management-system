package com.claimsplatform.management.api.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Team performance report response (feature-specs/reporting-and-liability-exposure.md §6).
 */
public record TeamPerformanceResponse(
		Instant generatedAt,
		LocalDate from,
		LocalDate to,
		List<PersonPerformanceResponse> people,
		TeamPerformanceSummaryResponse team
) {
}
