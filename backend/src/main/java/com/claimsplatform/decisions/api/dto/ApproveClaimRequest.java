package com.claimsplatform.decisions.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ApproveClaimRequest(
		@NotNull(message = "Settlement amount is required")
		@DecimalMin(value = "0.01", message = "Settlement amount must be greater than 0")
		@DecimalMax(value = "999999999999.99", message = "Settlement amount must not exceed 999999999999.99")
		@Digits(integer = 12, fraction = 2, message = "Settlement amount must have at most 2 decimal places")
		BigDecimal settlementAmount,

		@Size(max = 1000, message = "Approval note must not exceed 1000 characters")
		String note
) {

	public ApproveClaimRequest {
		if (note != null) {
			String trimmed = note.trim();
			note = trimmed.isEmpty() ? null : trimmed;
		}
	}
}
