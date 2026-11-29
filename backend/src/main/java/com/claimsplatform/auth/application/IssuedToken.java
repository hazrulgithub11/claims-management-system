package com.claimsplatform.auth.application;

import java.time.Instant;

/**
 * Signed JWT access token and its UTC expiry timestamp.
 */
public record IssuedToken(
		String accessToken,
		Instant expiresAt
) {
}
