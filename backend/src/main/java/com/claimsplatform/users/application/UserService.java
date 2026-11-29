package com.claimsplatform.users.application;

import com.claimsplatform.shared.error.ConflictException;
import com.claimsplatform.shared.error.NotFoundException;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import com.claimsplatform.users.infrastructure.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Public application service for the {@code users} module (architecture.md §3.2 boundary rule 1).
 */
@Service
public class UserService {

	public static final String EMAIL_ALREADY_REGISTERED_CODE = "EMAIL_ALREADY_REGISTERED";

	private final UserRepository userRepository;
	private final Clock clock;

	public UserService(UserRepository userRepository, Clock clock) {
		this.userRepository = userRepository;
		this.clock = clock;
	}

	/**
	 * AUTH-1 / AUTH-8: creates a new CLAIMANT account with normalized unique email, returning 409 on duplicates.
	 */
	@Transactional
	public User registerClaimant(String name, String rawEmail, String passwordHash) {
		Objects.requireNonNull(name, "name must not be null");
		Objects.requireNonNull(rawEmail, "email must not be null");
		Objects.requireNonNull(passwordHash, "passwordHash must not be null");

		String normalizedEmail = User.normalizeEmail(rawEmail);
		if (userRepository.existsByEmail(normalizedEmail)) {
			throw new ConflictException(EMAIL_ALREADY_REGISTERED_CODE, "An account with this email already exists.");
		}

		User claimant = new User(name.trim(), normalizedEmail, passwordHash, UserRole.CLAIMANT, Instant.now(clock));
		try {
			return userRepository.saveAndFlush(claimant);
		} catch (DataIntegrityViolationException ex) {
			throw new ConflictException(EMAIL_ALREADY_REGISTERED_CODE, "An account with this email already exists.");
		}
	}

	/**
	 * Looks up a user by case-insensitive, trimmed email address.
	 */
	@Transactional(readOnly = true)
	public Optional<User> findByEmail(String rawEmail) {
		if (rawEmail == null || rawEmail.isBlank()) {
			return Optional.empty();
		}
		return userRepository.findByEmail(User.normalizeEmail(rawEmail));
	}

	/**
	 * Looks up a user by primary key.
	 */
	@Transactional(readOnly = true)
	public Optional<User> findById(Long id) {
		if (id == null) {
			return Optional.empty();
		}
		return userRepository.findById(id);
	}

	/**
	 * Returns a user by id or throws 404 USER_NOT_FOUND.
	 */
	@Transactional(readOnly = true)
	public User getRequiredById(Long id) {
		return findById(id)
				.orElseThrow(() -> new NotFoundException("USER_NOT_FOUND", "User " + id + " not found."));
	}

	/**
	 * Batch-loads users by id for DTO enrichment without cross-module repository coupling.
	 */
	@Transactional(readOnly = true)
	public Map<Long, User> findAllByIds(Collection<Long> ids) {
		if (ids == null || ids.isEmpty()) {
			return Map.of();
		}
		Map<Long, User> result = new LinkedHashMap<>();
		for (User user : userRepository.findAllById(ids)) {
			result.put(user.getId(), user);
		}
		return result;
	}

	/**
	 * Returns all active officers ordered alphabetically by name.
	 */
	@Transactional(readOnly = true)
	public List<User> findActiveOfficers() {
		return userRepository.findByRoleAndActiveTrueOrderByNameAsc(UserRole.OFFICER);
	}

	/**
	 * Returns ids of users whose name contains the given substring (case-insensitive) for staff claim search.
	 */
	@Transactional(readOnly = true)
	public Set<Long> findIdsByNameContainingIgnoreCase(String query) {
		if (query == null || query.isBlank()) {
			return Set.of();
		}
		return userRepository.findIdsByNameContainingIgnoreCase(query.trim());
	}
}
