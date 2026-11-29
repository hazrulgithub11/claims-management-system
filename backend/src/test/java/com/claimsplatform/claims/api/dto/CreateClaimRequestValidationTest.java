package com.claimsplatform.claims.api.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.claimsplatform.claims.domain.ClaimType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CreateClaimRequestValidationTest {

	private static Validator validator;

	@BeforeAll
	static void setUpValidator() {
		validator = Validation.buildDefaultValidatorFactory().getValidator();
	}

	@Test
	void validRequestPassesValidationAndNormalizesMarketAndDescription() {
		CreateClaimRequest request = new CreateClaimRequest(
				ClaimType.MOTOR,
				"  xa  ",
				LocalDate.of(2026, 11, 20),
				"  Rear-ended at traffic lights; bumper damaged.  ",
				new BigDecimal("4500.00")
		);

		assertThat(validator.validate(request)).isEmpty();
		assertThat(request.market()).isEqualTo("XA");
		assertThat(request.incidentDescription()).isEqualTo("Rear-ended at traffic lights; bumper damaged.");
	}

	@Test
	void rejectsInvalidAmountsAndDescriptionLengths() {
		CreateClaimRequest zeroLoss = new CreateClaimRequest(
				ClaimType.PROPERTY,
				"XA",
				LocalDate.of(2026, 11, 20),
				"Water pipe burst in kitchen causing floor damage.",
				BigDecimal.ZERO
		);
		assertThat(fieldNames(validator.validate(zeroLoss))).contains("estimatedLoss");

		CreateClaimRequest tooManyDecimals = new CreateClaimRequest(
				ClaimType.PROPERTY,
				"XA",
				LocalDate.of(2026, 11, 20),
				"Water pipe burst in kitchen causing floor damage.",
				new BigDecimal("100.123")
		);
		assertThat(fieldNames(validator.validate(tooManyDecimals))).contains("estimatedLoss");

		CreateClaimRequest tooShortDescription = new CreateClaimRequest(
				ClaimType.MOTOR,
				"XA",
				LocalDate.of(2026, 11, 20),
				"   too short   ",
				new BigDecimal("250.00")
		);
		assertThat(fieldNames(validator.validate(tooShortDescription))).contains("incidentDescription");

		CreateClaimRequest tooLongDescription = new CreateClaimRequest(
				ClaimType.MOTOR,
				"XA",
				LocalDate.of(2026, 11, 20),
				"a".repeat(4001),
				new BigDecimal("250.00")
		);
		assertThat(fieldNames(validator.validate(tooLongDescription))).contains("incidentDescription");
	}

	private Set<String> fieldNames(Set<ConstraintViolation<CreateClaimRequest>> violations) {
		return violations.stream().map(v -> v.getPropertyPath().toString()).collect(java.util.stream.Collectors.toSet());
	}
}
