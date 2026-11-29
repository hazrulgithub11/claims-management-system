package com.claimsplatform.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.claimsplatform.auth.application.IssuedToken;
import com.claimsplatform.auth.application.JwtTokenService;
import com.claimsplatform.shared.config.AppProperties;
import com.claimsplatform.shared.error.UnauthorizedException;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import com.claimsplatform.users.domain.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

class JwtSecurityTest {

	private static final String VALID_SECRET = "0123456789abcdef0123456789abcdef";
	private static final Instant NOW = Instant.parse("2026-11-29T10:00:00Z");

	private final SecurityConfig securityConfig = new SecurityConfig();
	private final CurrentUserProvider currentUserProvider = new CurrentUserProvider();

	@Test
	void rejectsMissingBlankOrShortJwtSecretWithoutLeakingSecret() {
		assertThatThrownBy(() -> SecurityConfig.createHmacSecretKey(null))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("32");

		assertThatThrownBy(() -> SecurityConfig.createHmacSecretKey("   "))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("32");

		String shortSecret = "too-short-secret-value-31-bytes";
		assertThat(shortSecret.getBytes()).hasSize(31);
		assertThatThrownBy(() -> SecurityConfig.createHmacSecretKey(shortSecret))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("32")
				.hasMessageNotContaining(shortSecret);

		SecretKey key = SecurityConfig.createHmacSecretKey(VALID_SECRET);
		assertThat(key.getAlgorithm()).isEqualTo("HmacSHA256");
		assertThat(key.getEncoded()).hasSize(32);
	}

	@Test
	void issuesAndDecodesJwtRoundTripWithExpectedClaimsAndCurrentUser() {
		AppProperties props = propertiesWith(VALID_SECRET, 30, "claims-platform");
		SecretKey key = securityConfig.jwtSecretKey(props);
		JwtEncoder encoder = securityConfig.jwtEncoder(key);
		JwtDecoder decoder = securityConfig.jwtDecoder(key, props);
		Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);

		JwtTokenService tokenService = new JwtTokenService(encoder, props, fixedClock);
		IssuedToken issued = tokenService.issue(42L, "officer1@example.test", "Officer One", UserRole.OFFICER);

		assertThat(issued.accessToken()).isNotBlank();
		assertThat(issued.expiresAt()).isEqualTo(NOW.plusSeconds(30 * 60));

		// Decode without real-time expiry rejection by decoding with a validator that checks structure/signature
		// or issue using current system clock for full decoder verification:
		Clock liveClock = Clock.systemUTC();
		JwtTokenService liveTokenService = new JwtTokenService(encoder, props, liveClock);
		IssuedToken liveIssued = liveTokenService.issue(42L, "officer1@example.test", "Officer One", UserRole.OFFICER);

		Jwt decoded = decoder.decode(liveIssued.accessToken());
		assertThat(decoded.getClaimAsString("iss")).isEqualTo("claims-platform");
		assertThat(decoded.getSubject()).isEqualTo("42");
		assertThat(decoded.getClaimAsString("email")).isEqualTo("officer1@example.test");
		assertThat(decoded.getClaimAsString("name")).isEqualTo("Officer One");
		assertThat(decoded.getClaimAsStringList("roles")).containsExactly("OFFICER");
		assertThat(decoded.getExpiresAt()).isEqualTo(liveIssued.expiresAt());

		CurrentUser currentUser = currentUserProvider.fromJwt(decoded);
		assertThat(currentUser).isEqualTo(new CurrentUser(42L, "officer1@example.test", "Officer One", UserRole.OFFICER));
		assertThat(currentUser.isOfficer()).isTrue();
		assertThat(currentUser.isManager()).isFalse();
		assertThat(currentUser.isClaimant()).isFalse();
	}

	@Test
	void mapsRolesClaimToRolePrefixedAuthorities() {
		JwtAuthenticationConverter converter = securityConfig.jwtAuthenticationConverter();
		Jwt jwt = Jwt.withTokenValue("token")
				.header("alg", "HS256")
				.subject("7")
				.claim("email", "manager@example.test")
				.claim("name", "Claims Manager")
				.claim("roles", List.of("MANAGER"))
				.issuedAt(NOW)
				.expiresAt(NOW.plusSeconds(1800))
				.build();

		AbstractAuthenticationToken authentication = converter.convert(jwt);
		assertThat(authentication).isNotNull();
		assertThat(authentication.getAuthorities())
				.extracting(GrantedAuthority::getAuthority)
				.contains("ROLE_MANAGER")
				.doesNotContain("SCOPE_MANAGER");
	}

	@Test
	void currentUserProviderRejectsMissingOrInvalidClaims() {
		assertThatThrownBy(() -> currentUserProvider.fromAuthentication(null))
				.isInstanceOf(UnauthorizedException.class)
				.extracting("code")
				.isEqualTo("UNAUTHENTICATED");

		Jwt badSubjectJwt = Jwt.withTokenValue("token")
				.header("alg", "HS256")
				.subject("not-a-number")
				.claim("email", "a@b.test")
				.claim("name", "Alice")
				.claim("roles", List.of("CLAIMANT"))
				.build();

		assertThatThrownBy(() -> currentUserProvider.fromJwt(badSubjectJwt))
				.isInstanceOf(UnauthorizedException.class)
				.extracting("code")
				.isEqualTo("UNAUTHENTICATED");
	}

	private AppProperties propertiesWith(String secret, long ttlMinutes, String issuer) {
		return new AppProperties(
				new AppProperties.Jwt(secret, ttlMinutes, issuer),
				new AppProperties.Cors("http://localhost:5173"),
				new AppProperties.Storage("./data/uploads"),
				"XA:USD",
				null
		);
	}
}
