package com.claimsplatform.shared.error;

import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

	private final HttpStatus status;
	private final String code;
	private final List<FieldErrorDetail> errors;

	public ApiException(HttpStatus status, String code, String message) {
		this(status, code, message, null, null);
	}

	public ApiException(HttpStatus status, String code, String message, Throwable cause) {
		this(status, code, message, null, cause);
	}

	public ApiException(HttpStatus status, String code, String message, List<FieldErrorDetail> errors) {
		this(status, code, message, errors, null);
	}

	public ApiException(
			HttpStatus status,
			String code,
			String message,
			List<FieldErrorDetail> errors,
			Throwable cause
	) {
		super(message, cause);
		this.status = Objects.requireNonNull(status, "status must not be null");
		this.code = Objects.requireNonNull(code, "code must not be null");
		this.errors = errors == null || errors.isEmpty() ? null : List.copyOf(errors);
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getCode() {
		return code;
	}

	public List<FieldErrorDetail> getErrors() {
		return errors;
	}
}
