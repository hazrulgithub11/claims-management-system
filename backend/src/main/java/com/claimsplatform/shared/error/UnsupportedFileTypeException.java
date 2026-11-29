package com.claimsplatform.shared.error;

import org.springframework.http.HttpStatus;

public class UnsupportedFileTypeException extends ApiException {

	public static final String CODE = "UNSUPPORTED_FILE_TYPE";

	public UnsupportedFileTypeException(String message) {
		super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, CODE, message);
	}
}
