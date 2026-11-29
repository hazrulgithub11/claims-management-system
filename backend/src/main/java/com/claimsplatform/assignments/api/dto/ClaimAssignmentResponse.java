package com.claimsplatform.assignments.api.dto;

import com.claimsplatform.assignments.domain.AssignmentStatus;
import com.claimsplatform.shared.api.PersonSummaryResponse;
import java.time.Instant;

public record ClaimAssignmentResponse(
		Long id,
		PersonSummaryResponse officer,
		PersonSummaryResponse assignedBy,
		Instant assignedAt,
		Instant releasedAt,
		String releaseReason,
		AssignmentStatus assignmentStatus
) {
}
