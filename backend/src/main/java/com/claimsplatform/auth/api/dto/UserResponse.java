package com.claimsplatform.auth.api.dto;

import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;

public record UserResponse(
		Long id,
		String name,
		String email,
		UserRole role
) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
	}

	public static UserResponse from(CurrentUser currentUser) {
		return new UserResponse(currentUser.id(), currentUser.name(), currentUser.email(), currentUser.role());
	}
}
