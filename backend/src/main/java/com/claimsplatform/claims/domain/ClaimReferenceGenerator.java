package com.claimsplatform.claims.domain;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * Formats human-readable claim references as {@code CLM-<year>-<6 digits>} (SUB-7).
 */
public final class ClaimReferenceGenerator {

	private ClaimReferenceGenerator() {
	}

	public static String format(Instant createdAt, long sequenceNumber) {
		Objects.requireNonNull(createdAt, "createdAt must not be null");
		int year = createdAt.atZone(ZoneOffset.UTC).getYear();
		return format(year, sequenceNumber);
	}

	public static String format(int year, long sequenceNumber) {
		if (year < 1970 || year > 9999) {
			throw new IllegalArgumentException("Year out of range: " + year);
		}
		if (sequenceNumber <= 0) {
			throw new IllegalArgumentException("Sequence number must be positive: " + sequenceNumber);
		}
		return String.format("CLM-%d-%06d", year, sequenceNumber);
	}
}
