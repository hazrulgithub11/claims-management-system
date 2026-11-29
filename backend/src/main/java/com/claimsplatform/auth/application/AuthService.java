package com.claimsplatform.auth.application;

import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.auth.api.dto.LoginRequest;
import com.claimsplatform.auth.api.dto.LoginResponse;
import com.claimsplatform.auth.api.dto.RegisterRequest;
import com.claimsplatform.auth.api.dto.UserResponse;
import com.claimsplatform.shared.error.BadRequestException;
import com.claimsplatform.shared.error.UnauthorizedException;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import com.claimsplatform.users.application.UserService;
import com.claimsplatform.users.domain.User;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for claimant self-registration, credential login, and current-user lookup.
 */
@Service
public class AuthService {

	public static final String INVALID_CREDENTIALS_CODE = "INVALID_CREDENTIALS";
	public static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password";
	private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;

	private static final Logger log = LoggerFactory.getLogger(AuthService.class);

	private final UserService userService;
	private final PasswordEncoder passwordEncoder;
	private final JwtTokenService jwtTokenService;
	private final AuditService auditService;
	private final CurrentUserProvider currentUserProvider;

	public AuthService(
			UserService userService,
			PasswordEncoder passwordEncoder,
			JwtTokenService jwtTokenService,
			AuditService auditService,
			CurrentUserProvider currentUserProvider
	) {
		this.userService = userService;
		this.passwordEncoder = passwordEncoder;
		this.jwtTokenService = jwtTokenService;
		this.auditService = auditService;
		this.currentUserProvider = currentUserProvider;
	}

	/**
	 * AUTH-1 / AUTH-3 / AUTH-7 / AUTH-8: registers a CLAIMANT account and writes USER_REGISTERED in one transaction.
	 */
	@Transactional
	public UserResponse register(RegisterRequest request) {
		if (request.password().getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_PASSWORD_BYTES) {
			throw new BadRequestException("Password must be at most 72 bytes");
		}

		String passwordHash = passwordEncoder.encode(request.password());
		User user = userService.registerClaimant(request.name(), request.email(), passwordHash);

		auditService.record(
				AuditEntityType.USER,
				user.getId(),
				AuditAction.USER_REGISTERED,
				user.getId(),
				user.getRole().name(),
				Map.of("email", user.getEmail())
		);

		log.info("Registered claimant account id={}", user.getId());
		return UserResponse.from(user);
	}

	/**
	 * AUTH-3 / AUTH-4: verifies active user credentials with BCrypt and issues a short-lived HS256 JWT.
	 */
	@Transactional(readOnly = true)
	public LoginResponse login(LoginRequest request) {
		Optional<User> candidate = userService.findByEmail(request.email());
		if (candidate.isEmpty()) {
			throw invalidCredentials();
		}

		User user = candidate.get();
		if (!user.isActive() || !matchesPassword(request.password(), user.getPasswordHash())) {
			throw invalidCredentials();
		}

		IssuedToken token = jwtTokenService.issue(user);
		return new LoginResponse(
				token.accessToken(),
				LoginResponse.BEARER_TOKEN_TYPE,
				token.expiresAt(),
				UserResponse.from(user)
		);
	}

	/**
	 * Returns profile information for the currently authenticated user.
	 */
	@Transactional(readOnly = true)
	public UserResponse me() {
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();
		return userService.findById(currentUser.id())
				.map(UserResponse::from)
				.orElseGet(() -> UserResponse.from(currentUser));
	}

	private boolean matchesPassword(String rawPassword, String passwordHash) {
		if (rawPassword == null || rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_PASSWORD_BYTES) {
			return false;
		}
		return passwordEncoder.matches(rawPassword, passwordHash);
	}

	private UnauthorizedException invalidCredentials() {
		return new UnauthorizedException(INVALID_CREDENTIALS_CODE, INVALID_CREDENTIALS_MESSAGE);
	}
}
