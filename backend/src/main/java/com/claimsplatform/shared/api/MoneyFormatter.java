package com.claimsplatform.shared.api;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Formats monetary values as 2-decimal strings per architecture.md §8.1 and feature-specs/README.md.
 */
public final class MoneyFormatter {

	private MoneyFormatter() {
	}

	public static String format(BigDecimal amount) {
		if (amount == null) {
			return null;
		}
		return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
	}
}
