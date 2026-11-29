package com.claimsplatform.shared.error;

import org.springframework.http.HttpStatus;

public class ClaimAlreadyAssignedException extends ApiException {

	public static final String CODE = "CLAIM_ALREADY_ASSIGNED";

	public ClaimAlreadyAssignedException(String message) {
		super(HttpStatus.CONFLICT, CODE, message);
	}
}
