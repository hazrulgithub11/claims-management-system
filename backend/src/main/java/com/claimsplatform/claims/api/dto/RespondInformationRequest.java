package com.claimsplatform.claims.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record RespondInformationRequest(
		@NotBlank(message = "Response message is required")
		@Size(min = 1, max = 4000, message = "Response message must be between 1 and 4000 characters")
		String message,
		@Size(max = 20, message = "At most 20 documents may be linked to a response")
		List<@NotNull(message = "Document ID must not be null") @Positive(message = "Document ID must be positive") Long> documentIds
) {

	public RespondInformationRequest {
		if (message != null) {
			message = message.trim();
		}
		documentIds = documentIds != null
				? Collections.unmodifiableList(new ArrayList<>(documentIds))
				: List.of();
	}
}
