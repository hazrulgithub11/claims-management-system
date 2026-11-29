package com.claimsplatform.decisions.api.dto;

import jakarta.validation.constraints.Size;

public record SettleClaimRequest(
		@Size(max = 1000, message = "Settlement note must not exceed 1000 characters")
		String note
) {

	public SettleClaimRequest {
		if (note != null) {
			String trimmed = note.trim();
			note = trimmed.isEmpty() ? null : trimmed;
		}
	}
}
