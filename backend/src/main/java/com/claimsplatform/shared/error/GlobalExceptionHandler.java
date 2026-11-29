package com.claimsplatform.shared.error;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ProblemDetail> handleApiException(ApiException ex, HttpServletRequest request) {
		return problemResponse(ex.getStatus(), ex.getCode(), ex.getMessage(), request.getRequestURI(), ex.getErrors());
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ProblemDetail> handleConstraintViolation(
			ConstraintViolationException ex,
			HttpServletRequest request
	) {
		List<FieldErrorDetail> errors = ex.getConstraintViolations().stream()
				.map(v -> new FieldErrorDetail(extractLeafProperty(v), v.getMessage()))
				.toList();
		return problemResponse(
				HttpStatus.BAD_REQUEST,
				"VALIDATION_FAILED",
				"Request validation failed",
				request.getRequestURI(),
				errors
		);
	}

	@ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
	public ResponseEntity<ProblemDetail> handleOptimisticLock(Exception ex, HttpServletRequest request) {
		log.debug("Optimistic locking conflict on {}", request.getRequestURI(), ex);
		return problemResponse(
				HttpStatus.CONFLICT,
				"CONCURRENT_MODIFICATION",
				"The resource was modified by another request. Please refresh and try again.",
				request.getRequestURI(),
				null
		);
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
		return problemResponse(
				HttpStatus.FORBIDDEN,
				"FORBIDDEN",
				"You do not have permission to perform this action.",
				request.getRequestURI(),
				null
		);
	}

	@ExceptionHandler(AuthenticationException.class)
	public ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
		return problemResponse(
				HttpStatus.UNAUTHORIZED,
				"UNAUTHENTICATED",
				"Authentication is required to access this resource.",
				request.getRequestURI(),
				null
		);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
		String path = request.getRequestURI();
		log.error("Unhandled exception for request {}", path, ex);
		return problemResponse(
				HttpStatus.INTERNAL_SERVER_ERROR,
				"INTERNAL_ERROR",
				"An unexpected error occurred.",
				path,
				null
		);
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(
			MethodArgumentNotValidException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request
	) {
		List<FieldErrorDetail> errors = new ArrayList<>();
		for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
			String message = fieldError.getDefaultMessage() != null ? fieldError.getDefaultMessage() : "Invalid value";
			errors.add(new FieldErrorDetail(fieldError.getField(), message));
		}
		for (ObjectError globalError : ex.getBindingResult().getGlobalErrors()) {
			String message = globalError.getDefaultMessage() != null ? globalError.getDefaultMessage() : "Invalid value";
			errors.add(new FieldErrorDetail(globalError.getObjectName(), message));
		}
		return problemObjectResponse(
				HttpStatus.BAD_REQUEST,
				"VALIDATION_FAILED",
				"Request validation failed",
				extractPath(request),
				errors,
				headers
		);
	}

	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(
			HandlerMethodValidationException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request
	) {
		List<FieldErrorDetail> errors = new ArrayList<>();
		for (ParameterValidationResult result : ex.getParameterValidationResults()) {
			String paramName = result.getMethodParameter().getParameterName();
			if (paramName == null) {
				paramName = "parameter";
			}
			for (MessageSourceResolvable resolvable : result.getResolvableErrors()) {
				String field = resolvable instanceof FieldError fe ? fe.getField() : paramName;
				String message = resolvable.getDefaultMessage() != null ? resolvable.getDefaultMessage() : "Invalid value";
				errors.add(new FieldErrorDetail(field, message));
			}
		}
		return problemObjectResponse(
				HttpStatus.BAD_REQUEST,
				"VALIDATION_FAILED",
				"Request validation failed",
				extractPath(request),
				errors,
				headers
		);
	}

	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(
			HttpMessageNotReadableException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request
	) {
		return problemObjectResponse(
				HttpStatus.BAD_REQUEST,
				"VALIDATION_FAILED",
				"Malformed request body",
				extractPath(request),
				null,
				headers
		);
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(
			TypeMismatchException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request
	) {
		String fieldName = ex instanceof MethodArgumentTypeMismatchException mismatch
				? mismatch.getName()
				: ex.getPropertyName();
		List<FieldErrorDetail> errors = fieldName != null
				? List.of(new FieldErrorDetail(fieldName, "Invalid value"))
				: null;
		return problemObjectResponse(
				HttpStatus.BAD_REQUEST,
				"VALIDATION_FAILED",
				"Invalid request parameter",
				extractPath(request),
				errors,
				headers
		);
	}

	@Override
	protected ResponseEntity<Object> handleMissingServletRequestParameter(
			MissingServletRequestParameterException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request
	) {
		List<FieldErrorDetail> errors = List.of(
				new FieldErrorDetail(ex.getParameterName(), "Required parameter is missing")
		);
		return problemObjectResponse(
				HttpStatus.BAD_REQUEST,
				"VALIDATION_FAILED",
				"Missing required request parameter",
				extractPath(request),
				errors,
				headers
		);
	}

	@Override
	protected ResponseEntity<Object> handleMissingServletRequestPart(
			MissingServletRequestPartException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request
	) {
		List<FieldErrorDetail> errors = List.of(
				new FieldErrorDetail(ex.getRequestPartName(), "Required part is missing")
		);
		return problemObjectResponse(
				HttpStatus.BAD_REQUEST,
				"VALIDATION_FAILED",
				"Missing required multipart part",
				extractPath(request),
				errors,
				headers
		);
	}

	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
			MaxUploadSizeExceededException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request
	) {
		return problemObjectResponse(
				HttpStatus.CONTENT_TOO_LARGE,
				FileTooLargeException.CODE,
				"Uploaded file exceeds the maximum allowed size",
				extractPath(request),
				null,
				headers
		);
	}

	@Override
	protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
			HttpMediaTypeNotSupportedException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request
	) {
		return problemObjectResponse(
				HttpStatus.UNSUPPORTED_MEDIA_TYPE,
				UnsupportedFileTypeException.CODE,
				"Unsupported media type",
				extractPath(request),
				null,
				headers
		);
	}

	@Override
	protected ResponseEntity<Object> handleExceptionInternal(
			Exception ex,
			Object body,
			HttpHeaders headers,
			HttpStatusCode statusCode,
			WebRequest request
	) {
		String code = statusCode.is4xxClientError() ? "BAD_REQUEST" : "INTERNAL_ERROR";
		if (statusCode.value() == HttpStatus.NOT_FOUND.value()) {
			code = "NOT_FOUND";
		} else if (statusCode.value() == HttpStatus.METHOD_NOT_ALLOWED.value()) {
			code = "METHOD_NOT_ALLOWED";
		}
		String detail = statusCode.is5xxServerError()
				? "An unexpected error occurred."
				: (body instanceof ProblemDetail pd && pd.getDetail() != null ? pd.getDetail() : "Request could not be processed");
		return problemObjectResponse(statusCode, code, detail, extractPath(request), null, headers);
	}

	private ResponseEntity<ProblemDetail> problemResponse(
			HttpStatusCode status,
			String code,
			String detail,
			String instancePath,
			List<FieldErrorDetail> errors
	) {
		ProblemDetail problem = ProblemDetailFactory.create(status, code, detail, instancePath, errors);
		return ResponseEntity.status(status)
				.contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.body(problem);
	}

	private ResponseEntity<Object> problemObjectResponse(
			HttpStatusCode status,
			String code,
			String detail,
			String instancePath,
			List<FieldErrorDetail> errors,
			HttpHeaders headers
	) {
		ProblemDetail problem = ProblemDetailFactory.create(status, code, detail, instancePath, errors);
		HttpHeaders responseHeaders = new HttpHeaders();
		if (headers != null) {
			responseHeaders.putAll(headers);
		}
		responseHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
		return new ResponseEntity<>(problem, responseHeaders, status);
	}

	private String extractPath(WebRequest request) {
		if (request instanceof ServletWebRequest servletRequest) {
			return servletRequest.getRequest().getRequestURI();
		}
		return null;
	}

	private String extractLeafProperty(ConstraintViolation<?> violation) {
		String leaf = null;
		for (Path.Node node : violation.getPropertyPath()) {
			leaf = node.getName();
		}
		return leaf != null && !leaf.isBlank() ? leaf : violation.getPropertyPath().toString();
	}
}
