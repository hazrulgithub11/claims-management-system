package com.claimsplatform.claims.api.dto;

import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import java.time.Instant;
import java.time.LocalDate;

public record ClaimSummaryResponse(
		Long id,
		String claimReference,
		ClaimType claimType,
		String market,
		String currency,
		ClaimStatus status,
		LocalDate incidentDate,
		String estimatedLoss,
		String settlementAmount,
		String claimantName,
		String currentOfficerName,
		Instant createdAt,
		Instant updatedAt
) {
}
