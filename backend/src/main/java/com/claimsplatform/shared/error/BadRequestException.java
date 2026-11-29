package com.claimsplatform.shared.error;

import java.util.List;
import org.springframework.http.HttpStatus;

public class BadRequestException extends ApiException {

	public static final String DEFAULT_CODE = "VALIDATION_FAILED";

	public BadRequestException(String message) {
		super(HttpStatus.BAD_REQUEST, DEFAULT_CODE, message);
	}

	public BadRequestException(String code, String message) {
		super(HttpStatus.BAD_REQUEST, code, message);
	}

	public BadRequestException(String message, List<FieldErrorDetail> errors) {
		super(HttpStatus.BAD_REQUEST, DEFAULT_CODE, message, errors);
	}

	public static BadRequestException fieldError(String field, String message) {
		return new BadRequestException("Request validation failed", List.of(new FieldErrorDetail(field, message)));
	}

	public static BadRequestException validationFailed(List<FieldErrorDetail> errors) {
		return new BadRequestException("Request validation failed", errors);
	}
}
