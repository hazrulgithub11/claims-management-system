package com.claimsplatform.management.domain;

import com.claimsplatform.shared.error.BadRequestException;
import java.util.Locale;

/**
 * Grouping dimensions supported by {@code GET /api/management/liability-exposure} (reporting spec §6).
 */
public enum LiabilityGroupBy {
	NONE,
	MARKET,
	CLAIM_TYPE;

	public static LiabilityGroupBy parse(String raw) {
		if (raw == null || raw.isBlank()) {
			return NONE;
		}
		return switch (raw.trim().toLowerCase(Locale.ROOT)) {
			case "none" -> NONE;
			case "market" -> MARKET;
			case "claimtype", "claim_type" -> CLAIM_TYPE;
			default -> throw BadRequestException.fieldError(
					"groupBy",
					"Unsupported groupBy value '" + raw.trim() + "'; allowed values are none, market, claimType"
			);
		};
	}
}
