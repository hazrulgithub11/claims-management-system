package com.claimsplatform.shared.error;

import org.springframework.http.HttpStatus;

public class UnauthorizedException extends ApiException {

	public static final String DEFAULT_CODE = "UNAUTHENTICATED";

	public UnauthorizedException(String message) {
		super(HttpStatus.UNAUTHORIZED, DEFAULT_CODE, message);
	}

	public UnauthorizedException(String code, String message) {
		super(HttpStatus.UNAUTHORIZED, code, message);
	}
}
