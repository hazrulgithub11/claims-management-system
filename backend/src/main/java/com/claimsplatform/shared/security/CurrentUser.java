package com.claimsplatform.shared.security;

import com.claimsplatform.users.domain.UserRole;
import java.util.Objects;

/**
 * Authenticated principal extracted from the verified JWT.
 */
public record CurrentUser(
		Long id,
		String email,
		String name,
		UserRole role
) {

	public CurrentUser {
		Objects.requireNonNull(id, "id must not be null");
		Objects.requireNonNull(email, "email must not be null");
		Objects.requireNonNull(name, "name must not be null");
		Objects.requireNonNull(role, "role must not be null");
	}

	public boolean isClaimant() {
		return role == UserRole.CLAIMANT;
	}

	public boolean isOfficer() {
		return role == UserRole.OFFICER;
	}

	public boolean isManager() {
		return role == UserRole.MANAGER;
	}
}
