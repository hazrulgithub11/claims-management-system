package com.claimsplatform.auth.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Public claimant registration payload. Unknown fields (including any client-supplied {@code role}) are ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RegisterRequest(
		@NotBlank(message = "Name is required")
		@Size(min = 1, max = 100, message = "Name must be between 1 and 100 characters")
		String name,

		@NotBlank(message = "Email is required")
		@Email(message = "Email must be a valid email address")
		@Size(max = 254, message = "Email must be at most 254 characters")
		String email,

		@NotBlank(message = "Password is required")
		@Size(min = 8, message = "Password must be at least 8 characters")
		@MaxUtf8Bytes(value = 72, message = "Password must be at most 72 bytes")
		String password
) {

	public RegisterRequest {
		if (name != null) {
			name = name.trim();
		}
		if (email != null) {
			email = email.trim();
		}
	}
}
