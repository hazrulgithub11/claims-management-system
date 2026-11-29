package com.claimsplatform.auth.application;

import com.claimsplatform.shared.config.AppProperties;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Issues HS256-signed short-lived JWT access tokens for authenticated users (ADR-0004).
 */
@Service
public class JwtTokenService {

	private final JwtEncoder jwtEncoder;
	private final AppProperties appProperties;
	private final Clock clock;

	public JwtTokenService(JwtEncoder jwtEncoder, AppProperties appProperties, Clock clock) {
		this.jwtEncoder = jwtEncoder;
		this.appProperties = appProperties;
		this.clock = clock;
	}

	/**
	 * Issues an HS256 JWT containing iss, sub, email, name, roles, iat and exp claims.
	 */
	public IssuedToken issue(User user) {
		Objects.requireNonNull(user, "user must not be null");
		Objects.requireNonNull(user.getId(), "user.id must not be null");
		return issue(user.getId(), user.getEmail(), user.getName(), user.getRole());
	}

	/**
	 * Issues an HS256 JWT from explicit user identity attributes.
	 */
	public IssuedToken issue(Long userId, String email, String name, UserRole role) {
		Objects.requireNonNull(userId, "userId must not be null");
		Objects.requireNonNull(email, "email must not be null");
		Objects.requireNonNull(name, "name must not be null");
		Objects.requireNonNull(role, "role must not be null");

		Instant issuedAt = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS);
		long ttlMinutes = appProperties.jwt().ttlMinutes();
		Instant expiresAt = issuedAt.plus(Duration.ofMinutes(ttlMinutes));

		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(appProperties.jwt().issuer())
				.subject(String.valueOf(userId))
				.claim("email", email)
				.claim("name", name)
				.claim("roles", List.of(role.name()))
				.issuedAt(issuedAt)
				.expiresAt(expiresAt)
				.build();

		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		String tokenValue = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new IssuedToken(tokenValue, expiresAt);
	}
}
