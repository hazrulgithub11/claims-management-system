package com.claimsplatform.management.domain;

import com.claimsplatform.shared.error.BadRequestException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Pure calculation and date-range helpers for team performance reporting (reporting spec §3, OQ-13).
 */
public final class PerformanceMetricsCalculator {

	private static final BigDecimal SECONDS_PER_HOUR = BigDecimal.valueOf(3600);
	private static final int HOURS_SCALE = 1;

	private PerformanceMetricsCalculator() {
	}

	/**
	 * Validates an optional inclusive UTC date range, rejecting {@code from > to} with HTTP 400.
	 */
	public static DateRangeBounds toUtcBounds(LocalDate from, LocalDate to) {
		if (from != null && to != null && from.isAfter(to)) {
			throw BadRequestException.fieldError("from", "'from' date must not be after 'to' date");
		}
		Instant fromInclusive = from != null ? from.atStartOfDay(ZoneOffset.UTC).toInstant() : null;
		Instant toExclusive = to != null ? to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant() : null;
		return new DateRangeBounds(fromInclusive, toExclusive);
	}

	/**
	 * Converts exact summed elapsed seconds and sample count to average hours rounded to 1 decimal place.
	 * Returns {@code null} when there are no samples (never 0 or NaN, per reporting spec §3).
	 */
	public static BigDecimal averageHoursFromSeconds(BigDecimal totalSeconds, long count) {
		if (count <= 0 || totalSeconds == null) {
			return null;
		}
		BigDecimal divisor = BigDecimal.valueOf(count).multiply(SECONDS_PER_HOUR);
		return totalSeconds.divide(divisor, HOURS_SCALE, RoundingMode.HALF_UP);
	}

	public record DateRangeBounds(Instant fromInclusive, Instant toExclusive) {
	}
}
