package com.claimsplatform.auth.api.dto;

import java.time.Instant;

public record LoginResponse(
		String accessToken,
		String tokenType,
		Instant expiresAt,
		UserResponse user
) {

	public static final String BEARER_TOKEN_TYPE = "Bearer";
}
