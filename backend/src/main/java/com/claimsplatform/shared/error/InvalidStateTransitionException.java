package com.claimsplatform.shared.error;

import org.springframework.http.HttpStatus;

public class InvalidStateTransitionException extends ApiException {

	public static final String CODE = "INVALID_STATE_TRANSITION";

	public InvalidStateTransitionException(String message) {
		super(HttpStatus.CONFLICT, CODE, message);
	}
}
