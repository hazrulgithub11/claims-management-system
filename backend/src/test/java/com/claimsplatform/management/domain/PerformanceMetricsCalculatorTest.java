package com.claimsplatform.management.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.claimsplatform.management.domain.PerformanceMetricsCalculator.DateRangeBounds;
import com.claimsplatform.shared.error.BadRequestException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PerformanceMetricsCalculatorTest {

	@Test
	void averageHoursReturnsNullWhenNoSamplesOrNullTotalSeconds() {
		assertThat(PerformanceMetricsCalculator.averageHoursFromSeconds(null, 0)).isNull();
		assertThat(PerformanceMetricsCalculator.averageHoursFromSeconds(BigDecimal.ZERO, 0)).isNull();
		assertThat(PerformanceMetricsCalculator.averageHoursFromSeconds(new BigDecimal("3600"), 0)).isNull();
		assertThat(PerformanceMetricsCalculator.averageHoursFromSeconds(null, 3)).isNull();
		assertThat(PerformanceMetricsCalculator.averageHoursFromSeconds(new BigDecimal("7200"), -1)).isNull();
	}

	@Test
	void averageHoursComputesExactRoundedValuesWithHalfUp() {
		// 9000s / 1 = 2.5h
		assertThat(PerformanceMetricsCalculator.averageHoursFromSeconds(new BigDecimal("9000"), 1))
				.isEqualByComparingTo(new BigDecimal("2.5"));
		// 0s / 1 = 0.0h (a real decision made immediately is 0.0, distinct from null when no decisions)
		assertThat(PerformanceMetricsCalculator.averageHoursFromSeconds(BigDecimal.ZERO, 1))
				.isEqualByComparingTo(new BigDecimal("0.0"));
		// (12.5h + 6.0h) / 2 = 9.25h -> HALF_UP to 1 decimal = 9.3
		assertThat(PerformanceMetricsCalculator.averageHoursFromSeconds(new BigDecimal("66600"), 2))
				.isEqualByComparingTo(new BigDecimal("9.3"));
		// (24.0h + 12.5h + 12.0h) / 3 = 16.1666...h -> 16.2
		assertThat(PerformanceMetricsCalculator.averageHoursFromSeconds(new BigDecimal("174600"), 3))
				.isEqualByComparingTo(new BigDecimal("16.2"));
	}

	@Test
	void dateRangeBoundsConvertInclusiveUtcDatesAndRejectInvertedRange() {
		DateRangeBounds unbounded = PerformanceMetricsCalculator.toUtcBounds(null, null);
		assertThat(unbounded.fromInclusive()).isNull();
		assertThat(unbounded.toExclusive()).isNull();

		LocalDate day = LocalDate.of(2026, 11, 29);
		DateRangeBounds singleDay = PerformanceMetricsCalculator.toUtcBounds(day, day);
		assertThat(singleDay.fromInclusive()).isEqualTo(Instant.parse("2026-11-29T00:00:00Z"));
		assertThat(singleDay.toExclusive()).isEqualTo(Instant.parse("2026-11-30T00:00:00Z"));

		LocalDate from = LocalDate.of(2026, 11, 20);
		LocalDate to = LocalDate.of(2026, 11, 10);
		assertThatThrownBy(() -> PerformanceMetricsCalculator.toUtcBounds(from, to))
				.isInstanceOf(BadRequestException.class)
				.satisfies(ex -> {
					BadRequestException bad = (BadRequestException) ex;
					assertThat(bad.getCode()).isEqualTo("VALIDATION_FAILED");
					assertThat(bad.getErrors()).anyMatch(e -> "from".equals(e.field()));
				});
	}

	@Test
	void liabilityGroupByParsesValidValuesAndRejectsUnknown() {
		assertThat(LiabilityGroupBy.parse(null)).isEqualTo(LiabilityGroupBy.NONE);
		assertThat(LiabilityGroupBy.parse("")).isEqualTo(LiabilityGroupBy.NONE);
		assertThat(LiabilityGroupBy.parse("none")).isEqualTo(LiabilityGroupBy.NONE);
		assertThat(LiabilityGroupBy.parse("market")).isEqualTo(LiabilityGroupBy.MARKET);
		assertThat(LiabilityGroupBy.parse("claimType")).isEqualTo(LiabilityGroupBy.CLAIM_TYPE);
		assertThat(LiabilityGroupBy.parse("CLAIM_TYPE")).isEqualTo(LiabilityGroupBy.CLAIM_TYPE);

		assertThatThrownBy(() -> LiabilityGroupBy.parse("officer"))
				.isInstanceOf(BadRequestException.class)
				.satisfies(ex -> {
					BadRequestException bad = (BadRequestException) ex;
					assertThat(bad.getCode()).isEqualTo("VALIDATION_FAILED");
					assertThat(bad.getErrors()).anyMatch(e -> "groupBy".equals(e.field()));
				});
	}
}
