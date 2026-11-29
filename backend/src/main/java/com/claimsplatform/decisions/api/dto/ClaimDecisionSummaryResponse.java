package com.claimsplatform.decisions.api.dto;

import com.claimsplatform.decisions.domain.DecisionMakerRole;
import com.claimsplatform.decisions.domain.DecisionType;
import com.claimsplatform.shared.api.PersonSummaryResponse;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

public record ClaimDecisionSummaryResponse(
		DecisionType decision,
		String reason,
		String settlementAmount,
		@JsonInclude(JsonInclude.Include.NON_NULL)
		PersonSummaryResponse decidedBy,
		DecisionMakerRole decidedByRole,
		Instant decidedAt
) {
}
