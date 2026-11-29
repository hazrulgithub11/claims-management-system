package com.claimsplatform.claims.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RequestInformationRequest(
		@NotBlank(message = "Information request message is required")
		@Size(min = 5, max = 2000, message = "Information request message must be between 5 and 2000 characters")
		String message
) {

	public RequestInformationRequest {
		if (message != null) {
			message = message.trim();
		}
	}
}
