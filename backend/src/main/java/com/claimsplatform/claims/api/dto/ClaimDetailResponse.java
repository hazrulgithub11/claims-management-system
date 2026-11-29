package com.claimsplatform.claims.api.dto;

import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.decisions.api.dto.ClaimDecisionSummaryResponse;
import com.claimsplatform.shared.api.PersonSummaryResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ClaimDetailResponse(
		Long id,
		String claimReference,
		ClaimType claimType,
		String market,
		String currency,
		ClaimStatus status,
		LocalDate incidentDate,
		String incidentDescription,
		String estimatedLoss,
		String settlementAmount,
		PersonSummaryResponse claimant,
		PersonSummaryResponse currentOfficer,
		String withdrawalReason,
		Instant withdrawnAt,
		Instant settledAt,
		OpenInformationRequestSummaryResponse openInformationRequest,
		ClaimDecisionSummaryResponse decision,
		List<String> allowedActions,
		Instant createdAt,
		Instant updatedAt
) {
}
