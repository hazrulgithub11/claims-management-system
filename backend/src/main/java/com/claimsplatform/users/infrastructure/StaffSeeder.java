package com.claimsplatform.users.infrastructure;

import com.claimsplatform.shared.config.AppProperties;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent dev-only seeder creating pre-configured staff accounts from environment variables (ADR-0009).
 */
@Component
@Profile("dev")
public class StaffSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(StaffSeeder.class);

	private final AppProperties appProperties;
	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	public StaffSeeder(
			AppProperties appProperties,
			UserRepository userRepository,
			PasswordEncoder passwordEncoder,
			Clock clock
	) {
		this.appProperties = appProperties;
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		AppProperties.Seed seed = appProperties.seed();
		if (seed == null) {
			log.warn("Seed configuration is missing; skipping staff seeding");
			return;
		}

		seedAccount("manager", seed.managerEmail(), seed.managerPassword(), "Claims Manager", UserRole.MANAGER);
		seedAccount("officer1", seed.officer1Email(), seed.officer1Password(), "Officer One", UserRole.OFFICER);
		seedAccount("officer2", seed.officer2Email(), seed.officer2Password(), "Officer Two", UserRole.OFFICER);

		if (seed.demoData()) {
			seedAccount(
					"demo claimant",
					seed.demoClaimantEmail(),
					seed.demoClaimantPassword(),
					"Demo Claimant",
					UserRole.CLAIMANT
			);
			// TODO(#036): seed sample demo claims through Phase 2 domain services once implemented.
		}
	}

	private void seedAccount(
			String label,
			String rawEmail,
			String rawPassword,
			String displayName,
			UserRole role
	) {
		if (rawEmail == null || rawEmail.isBlank()) {
			log.warn("Skipping seeded {} account: email is not configured", label);
			return;
		}

		String email = User.normalizeEmail(rawEmail);

		if (rawPassword == null || rawPassword.isBlank()) {
			log.warn("Skipping seeded {} account ({}): password is not configured", label, email);
			return;
		}

		if (userRepository.existsByEmail(email)) {
			log.debug("Seeded {} account ({}) already exists; skipping", label, email);
			return;
		}

		String passwordHash = passwordEncoder.encode(rawPassword);
		User user = new User(displayName, email, passwordHash, role, Instant.now(clock));
		userRepository.save(user);
		log.info("Seeded {} account ({}) with role {}", label, email, role);
	}
}
