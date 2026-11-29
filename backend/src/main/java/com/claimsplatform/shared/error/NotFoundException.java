package com.claimsplatform.shared.error;

import org.springframework.http.HttpStatus;

public class NotFoundException extends ApiException {

	public static final String DEFAULT_CODE = "CLAIM_NOT_FOUND";

	public NotFoundException(String message) {
		super(HttpStatus.NOT_FOUND, DEFAULT_CODE, message);
	}

	public NotFoundException(String code, String message) {
		super(HttpStatus.NOT_FOUND, code, message);
	}
}
