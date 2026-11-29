package com.claimsplatform.claims.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class ClaimReferenceGeneratorTest {

	@Test
	void formatsReferenceWithUtcYearAndZeroPaddedSixDigitSequence() {
		assertThat(ClaimReferenceGenerator.format(2026, 1)).isEqualTo("CLM-2026-000001");
		assertThat(ClaimReferenceGenerator.format(2026, 42)).isEqualTo("CLM-2026-000042");
		assertThat(ClaimReferenceGenerator.format(2026, 999_999)).isEqualTo("CLM-2026-999999");
		assertThat(ClaimReferenceGenerator.format(2026, 1_000_000)).isEqualTo("CLM-2026-1000000");
		assertThat(ClaimReferenceGenerator.format(Instant.parse("2026-12-31T23:59:59Z"), 7))
				.isEqualTo("CLM-2026-000007");
	}

	@Test
	void rejectsNonPositiveSequenceOrOutOfRangeYear() {
		assertThatThrownBy(() -> ClaimReferenceGenerator.format(2026, 0))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> ClaimReferenceGenerator.format(2026, -5))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> ClaimReferenceGenerator.format(1969, 1))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
