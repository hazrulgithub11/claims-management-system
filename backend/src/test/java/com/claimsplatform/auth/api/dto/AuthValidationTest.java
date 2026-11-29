package com.claimsplatform.auth.api.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.claimsplatform.users.domain.User;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AuthValidationTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void normalizesEmailByTrimmingAndLowercasing() {
		assertThat(User.normalizeEmail("  Aisha.Rahman@Example.TEST  "))
				.isEqualTo("aisha.rahman@example.test");
	}

	@Test
	void registerRequestTrimsNameAndEmailAndAllowsValid72BytePassword() {
		String exact72Ascii = "a".repeat(72);
		RegisterRequest request = new RegisterRequest("  Aisha Rahman  ", "  Aisha@Example.Test ", exact72Ascii);

		assertThat(request.name()).isEqualTo("Aisha Rahman");
		assertThat(request.email()).isEqualTo("Aisha@Example.Test");
		assertThat(validator.validate(request)).isEmpty();
	}

	@Test
	void registerRequestRejectsPasswordExceeding72Utf8BytesIncludingMultiByteCharacters() {
		String ascii73 = "a".repeat(73);
		Set<ConstraintViolation<RegisterRequest>> asciiViolations = validator.validate(
				new RegisterRequest("Aisha", "aisha@example.test", ascii73)
		);
		assertThat(asciiViolations)
				.extracting(v -> v.getPropertyPath().toString())
				.containsExactly("password");

		// 37 'é' characters = 37 Java chars (<= 72), but 74 UTF-8 bytes (> 72 BCrypt limit)
		String multiByte74 = "é".repeat(37);
		assertThat(multiByte74.length()).isEqualTo(37);
		assertThat(multiByte74.getBytes(StandardCharsets.UTF_8)).hasSize(74);

		Set<ConstraintViolation<RegisterRequest>> multiByteViolations = validator.validate(
				new RegisterRequest("Aisha", "aisha@example.test", multiByte74)
		);
		assertThat(multiByteViolations)
				.extracting(v -> v.getPropertyPath().toString())
				.containsExactly("password");
	}
}
