package com.claimsplatform.users.api.dto;

public record OfficerSummaryResponse(
		Long id,
		String name,
		String email,
		long activeClaims
) {
}
