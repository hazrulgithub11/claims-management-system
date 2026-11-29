package com.claimsplatform.claims.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record WithdrawClaimRequest(
		@NotBlank(message = "Withdrawal reason is required")
		@Size(min = 5, max = 1000, message = "Withdrawal reason must be between 5 and 1000 characters")
		String reason
) {

	public WithdrawClaimRequest {
		if (reason != null) {
			reason = reason.trim();
		}
	}
}
