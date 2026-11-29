package com.claimsplatform.assignments.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReleaseClaimRequest(
		@NotBlank(message = "Release reason is required")
		@Size(min = 5, max = 1000, message = "Release reason must be between 5 and 1000 characters")
		String reason
) {

	public ReleaseClaimRequest {
		if (reason != null) {
			reason = reason.trim();
		}
	}
}
