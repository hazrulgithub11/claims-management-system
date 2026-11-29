package com.claimsplatform.shared.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.DummyController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandlerTest.DummyController.class, GlobalExceptionHandler.class})
class GlobalExceptionHandlerTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void validationErrorReturns400WithFieldErrors() throws Exception {
		mockMvc.perform(post("/test/errors/validate")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"reason\": \"\", \"amount\": -5}"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("https://claims-platform.local/problems/validation-failed"))
				.andExpect(jsonPath("$.title").value("Bad Request"))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.instance").value("/test/errors/validate"))
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors", hasSize(2)))
				.andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("reason", "amount")));
	}

	@Test
	void malformedJsonReturns400WithoutLeakingParserInternals() throws Exception {
		MvcResult result = mockMvc.perform(post("/test/errors/validate")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{not-valid-json"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.detail").value("Malformed request body"))
				.andReturn();

		assertThat(result.getResponse().getContentAsString()).doesNotContain("jackson");
	}

	@Test
	void missingRequestParamAndTypeMismatchReturn400ValidationFailed() throws Exception {
		mockMvc.perform(get("/test/errors/param"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[0].field").value("required"));

		mockMvc.perform(get("/test/errors/id/not-a-number"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[0].field").value("id"));
	}

	@Test
	void notFoundExceptionReturns404ProblemDetail() throws Exception {
		mockMvc.perform(get("/test/errors/not-found"))
				.andExpect(status().isNotFound())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("https://claims-platform.local/problems/claim-not-found"))
				.andExpect(jsonPath("$.title").value("Not Found"))
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.detail").value("Claim 99 not found"))
				.andExpect(jsonPath("$.instance").value("/test/errors/not-found"))
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));
	}

	@Test
	void conflictAndStateTransitionExceptionsReturn409ProblemDetail() throws Exception {
		mockMvc.perform(get("/test/errors/conflict"))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("https://claims-platform.local/problems/email-already-registered"))
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"));

		mockMvc.perform(get("/test/errors/invalid-transition"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

		mockMvc.perform(get("/test/errors/already-assigned"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("CLAIM_ALREADY_ASSIGNED"));
	}

	@Test
	void optimisticLockFailureReturns409ConcurrentModification() throws Exception {
		mockMvc.perform(get("/test/errors/optimistic-lock"))
				.andExpect(status().isConflict())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("https://claims-platform.local/problems/concurrent-modification"))
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.code").value("CONCURRENT_MODIFICATION"));
	}

	@Test
	void forbiddenAndUnauthorizedExceptionsReturn403And401() throws Exception {
		mockMvc.perform(get("/test/errors/forbidden"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CLAIM_NOT_ASSIGNED_TO_YOU"));

		mockMvc.perform(get("/test/errors/access-denied"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		mockMvc.perform(get("/test/errors/unauthorized"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

		mockMvc.perform(get("/test/errors/auth-exception"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void fileExceptionsReturn413And415() throws Exception {
		mockMvc.perform(get("/test/errors/max-upload"))
				.andExpect(status().isContentTooLarge())
				.andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));

		mockMvc.perform(get("/test/errors/unsupported-file"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));
	}

	@Test
	void unknownExceptionReturns500InternalErrorWithoutLeakingInternalDetails() throws Exception {
		MvcResult result = mockMvc.perform(get("/test/errors/boom"))
				.andExpect(status().isInternalServerError())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("https://claims-platform.local/problems/internal-error"))
				.andExpect(jsonPath("$.title").value("Internal Server Error"))
				.andExpect(jsonPath("$.status").value(500))
				.andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
				.andExpect(jsonPath("$.instance").value("/test/errors/boom"))
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
				.andReturn();

		String body = result.getResponse().getContentAsString();
		assertThat(body)
				.doesNotContain("SENSITIVE_SQL_DETAIL")
				.doesNotContain("RuntimeException")
				.doesNotContain("DummyController");
	}

	record SamplePayload(
			@NotBlank(message = "reason is required") String reason,
			@Positive(message = "amount must be positive") BigDecimal amount
	) {
	}

	@RestController
	@RequestMapping("/test/errors")
	static class DummyController {

		@PostMapping("/validate")
		void validate(@Valid @RequestBody SamplePayload payload) {
		}

		@GetMapping("/param")
		void param(@RequestParam("required") String required) {
		}

		@GetMapping("/id/{id}")
		void byId(@PathVariable("id") Long id) {
		}

		@GetMapping("/not-found")
		void notFound() {
			throw new NotFoundException("Claim 99 not found");
		}

		@GetMapping("/conflict")
		void conflict() {
			throw new ConflictException("EMAIL_ALREADY_REGISTERED", "Email already in use");
		}

		@GetMapping("/invalid-transition")
		void invalidTransition() {
			throw new InvalidStateTransitionException("Cannot approve from PENDING_ASSIGNMENT");
		}

		@GetMapping("/already-assigned")
		void alreadyAssigned() {
			throw new ClaimAlreadyAssignedException("Claim already assigned");
		}

		@GetMapping("/optimistic-lock")
		void optimisticLock() {
			throw new ObjectOptimisticLockingFailureException("Claim", 42L);
		}

		@GetMapping("/forbidden")
		void forbidden() {
			throw new ForbiddenOperationException("CLAIM_NOT_ASSIGNED_TO_YOU", "Claim is assigned to another officer");
		}

		@GetMapping("/access-denied")
		void accessDenied() {
			throw new AccessDeniedException("Access is denied");
		}

		@GetMapping("/unauthorized")
		void unauthorized() {
			throw new UnauthorizedException("INVALID_CREDENTIALS", "Invalid email or password");
		}

		@GetMapping("/auth-exception")
		void authException() {
			throw new BadCredentialsException("Bad token");
		}

		@GetMapping("/max-upload")
		void maxUpload() {
			throw new MaxUploadSizeExceededException(10_485_760L);
		}

		@GetMapping("/unsupported-file")
		void unsupportedFile() {
			throw new UnsupportedFileTypeException("Only PDF, JPEG, and PNG files are allowed");
		}

		@GetMapping("/boom")
		void boom() {
			throw new RuntimeException("SENSITIVE_SQL_DETAIL: relation secret_table failed");
		}
	}
}
