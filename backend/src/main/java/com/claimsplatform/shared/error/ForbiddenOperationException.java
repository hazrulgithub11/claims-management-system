package com.claimsplatform.shared.error;

import org.springframework.http.HttpStatus;

public class ForbiddenOperationException extends ApiException {

	public static final String DEFAULT_CODE = "FORBIDDEN";

	public ForbiddenOperationException(String message) {
		super(HttpStatus.FORBIDDEN, DEFAULT_CODE, message);
	}

	public ForbiddenOperationException(String code, String message) {
		super(HttpStatus.FORBIDDEN, code, message);
	}
}
