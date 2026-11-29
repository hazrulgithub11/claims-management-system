package com.claimsplatform.shared.security;

import com.claimsplatform.shared.error.UnauthorizedException;
import com.claimsplatform.users.domain.UserRole;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Extracts the authenticated {@link CurrentUser} from Spring Security's {@link SecurityContextHolder}.
 */
@Component
public class CurrentUserProvider {

	private static final String ROLE_PREFIX = "ROLE_";

	/**
	 * Returns the current authenticated user from the security context, or throws 401 UNAUTHENTICATED.
	 */
	public CurrentUser requireCurrentUser() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return fromAuthentication(authentication);
	}

	/**
	 * Extracts a {@link CurrentUser} from an {@link Authentication} backed by a {@link Jwt}.
	 */
	public CurrentUser fromAuthentication(Authentication authentication) {
		if (authentication == null || !authentication.isAuthenticated()) {
			throw new UnauthorizedException("Authentication is required to access this resource.");
		}
		if (authentication.getPrincipal() instanceof Jwt jwt) {
			return fromJwt(jwt, authentication);
		}
		throw new UnauthorizedException("Authentication is required to access this resource.");
	}

	/**
	 * Extracts a {@link CurrentUser} directly from a verified {@link Jwt}.
	 */
	public CurrentUser fromJwt(Jwt jwt) {
		return fromJwt(jwt, null);
	}

	private CurrentUser fromJwt(Jwt jwt, Authentication authentication) {
		if (jwt == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
			throw new UnauthorizedException("Authentication token is missing subject.");
		}
		Long userId;
		try {
			userId = Long.parseLong(jwt.getSubject());
		} catch (NumberFormatException ex) {
			throw new UnauthorizedException("Authentication token has invalid subject.");
		}

		String email = jwt.getClaimAsString("email");
		String name = jwt.getClaimAsString("name");
		if (email == null || email.isBlank() || name == null || name.isBlank()) {
			throw new UnauthorizedException("Authentication token is missing user identity claims.");
		}

		UserRole role = extractRole(jwt, authentication);
		return new CurrentUser(userId, email, name, role);
	}

	private UserRole extractRole(Jwt jwt, Authentication authentication) {
		List<String> rolesClaim = jwt.getClaimAsStringList("roles");
		if (rolesClaim != null && !rolesClaim.isEmpty()) {
			return parseRole(rolesClaim.getFirst());
		}
		if (authentication != null) {
			for (GrantedAuthority authority : authentication.getAuthorities()) {
				String value = authority.getAuthority();
				if (value != null && value.startsWith(ROLE_PREFIX)) {
					return parseRole(value.substring(ROLE_PREFIX.length()));
				}
			}
		}
		throw new UnauthorizedException("Authentication token is missing role claim.");
	}

	private UserRole parseRole(String rawRole) {
		try {
			return UserRole.valueOf(rawRole);
		} catch (IllegalArgumentException ex) {
			throw new UnauthorizedException("Authentication token contains an unsupported role.");
		}
	}
}
