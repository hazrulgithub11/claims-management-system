package com.claimsplatform.shared.error;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

/**
 * Shared factory for RFC 9457 ProblemDetail payloads used by GlobalExceptionHandler
 * and Spring Security 401/403 handlers (ADR-0010).
 */
public final class ProblemDetailFactory {

	public static final String PROBLEM_TYPE_PREFIX = "https://claims-platform.local/problems/";

	private ProblemDetailFactory() {
	}

	public static ProblemDetail create(HttpStatusCode status, String code, String detail, String instancePath) {
		return create(status, code, detail, instancePath, null);
	}

	public static ProblemDetail create(
			HttpStatusCode status,
			String code,
			String detail,
			String instancePath,
			List<FieldErrorDetail> errors
	) {
		Objects.requireNonNull(status, "status must not be null");
		Objects.requireNonNull(code, "code must not be null");

		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
		problem.setType(URI.create(PROBLEM_TYPE_PREFIX + toKebabCase(code)));
		HttpStatus resolved = HttpStatus.resolve(status.value());
		if (resolved != null) {
			problem.setTitle(resolved.getReasonPhrase());
		}
		if (instancePath != null && !instancePath.isBlank()) {
			problem.setInstance(URI.create(instancePath));
		}
		problem.setProperty("code", code);
		if (errors != null && !errors.isEmpty()) {
			problem.setProperty("errors", List.copyOf(errors));
		}
		return problem;
	}

	public static String toKebabCase(String upperSnakeCode) {
		return upperSnakeCode.trim().toLowerCase(Locale.ROOT).replace('_', '-');
	}
}
