package com.claimsplatform.claims.api.dto;

import com.claimsplatform.claims.domain.InformationRequestStatus;
import com.claimsplatform.shared.api.PersonSummaryResponse;
import java.time.Instant;

public record OpenInformationRequestSummaryResponse(
		Long id,
		String requestMessage,
		PersonSummaryResponse requestedBy,
		Instant requestedAt,
		InformationRequestStatus status
) {
}
