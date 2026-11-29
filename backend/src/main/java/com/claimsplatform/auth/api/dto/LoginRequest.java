package com.claimsplatform.auth.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LoginRequest(
		@NotBlank(message = "Email is required")
		@Email(message = "Email must be a valid email address")
		String email,

		@NotBlank(message = "Password is required")
		String password
) {

	public LoginRequest {
		if (email != null) {
			email = email.trim();
		}
	}
}
