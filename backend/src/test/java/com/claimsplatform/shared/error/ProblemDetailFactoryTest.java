package com.claimsplatform.shared.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

class ProblemDetailFactoryTest {

	@Test
	void createsRfc9457ProblemDetailWithKebabTypeAndCode() {
		ProblemDetail problem = ProblemDetailFactory.create(
				HttpStatus.CONFLICT,
				"CLAIM_ALREADY_ASSIGNED",
				"Claim was already picked up by another officer.",
				"/api/claims/42/assign"
		);

		assertThat(problem.getType())
				.isEqualTo(URI.create("https://claims-platform.local/problems/claim-already-assigned"));
		assertThat(problem.getTitle()).isEqualTo("Conflict");
		assertThat(problem.getStatus()).isEqualTo(409);
		assertThat(problem.getDetail()).isEqualTo("Claim was already picked up by another officer.");
		assertThat(problem.getInstance()).isEqualTo(URI.create("/api/claims/42/assign"));
		assertThat(problem.getProperties())
				.containsEntry("code", "CLAIM_ALREADY_ASSIGNED")
				.doesNotContainKey("errors");
	}

	@Test
	void includesValidationErrorsWhenPresent() {
		List<FieldErrorDetail> errors = List.of(new FieldErrorDetail("reason", "must not be blank"));
		ProblemDetail problem = ProblemDetailFactory.create(
				HttpStatus.BAD_REQUEST,
				"VALIDATION_FAILED",
				"Request validation failed",
				"/api/claims/42/withdraw",
				errors
		);

		assertThat(problem.getProperties())
				.containsEntry("code", "VALIDATION_FAILED")
				.containsEntry("errors", errors);
	}
}
