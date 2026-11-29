package com.claimsplatform.claims.api.dto;

import com.claimsplatform.claims.domain.ClaimType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

public record CreateClaimRequest(
		@NotNull(message = "Claim type is required")
		ClaimType claimType,

		@NotBlank(message = "Market is required")
		String market,

		@NotNull(message = "Incident date is required")
		LocalDate incidentDate,

		@NotBlank(message = "Incident description is required")
		@Size(min = 10, max = 4000, message = "Incident description must be between 10 and 4000 characters")
		String incidentDescription,

		@NotNull(message = "Estimated loss is required")
		@DecimalMin(value = "0.01", message = "Estimated loss must be greater than 0")
		@DecimalMax(value = "9999999999.99", message = "Estimated loss must not exceed 9999999999.99")
		@Digits(integer = 12, fraction = 2, message = "Estimated loss must have at most 2 decimal places")
		BigDecimal estimatedLoss
) {

	public CreateClaimRequest {
		if (market != null) {
			market = market.trim().toUpperCase(Locale.ROOT);
		}
		if (incidentDescription != null) {
			incidentDescription = incidentDescription.trim();
		}
	}
}
