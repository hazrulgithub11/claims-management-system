package com.claimsplatform.shared.error;

import org.springframework.http.HttpStatus;

public class FileTooLargeException extends ApiException {

	public static final String CODE = "FILE_TOO_LARGE";

	public FileTooLargeException(String message) {
		super(HttpStatus.CONTENT_TOO_LARGE, CODE, message);
	}
}
