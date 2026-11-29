package com.claimsplatform.assignments.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReassignClaimRequest(
		@NotNull(message = "Officer id is required")
		Long officerId,

		@NotBlank(message = "Reassignment reason is required")
		@Size(min = 5, max = 1000, message = "Reassignment reason must be between 5 and 1000 characters")
		String reason
) {

	public ReassignClaimRequest {
		if (reason != null) {
			reason = reason.trim();
		}
	}
}
