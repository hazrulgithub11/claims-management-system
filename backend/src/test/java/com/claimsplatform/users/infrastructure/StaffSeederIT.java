package com.claimsplatform.users.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.shared.config.DemoDataSeeder;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@ActiveProfiles({"test", "dev"})
@TestPropertySource(properties = {
		"app.seed.manager-email=  Manager@Example.Test ",
		"app.seed.manager-password=SeedManagerPass1!",
		"app.seed.officer1-email=officer1@example.test",
		"app.seed.officer1-password=SeedOfficer1Pass!",
		"app.seed.officer2-email=officer2@example.test",
		"app.seed.officer2-password=",
		"app.seed.demo-data=true",
		"app.seed.demo-claimant-email=Claimant@Example.Test",
		"app.seed.demo-claimant-password=SeedClaimantPass!"
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StaffSeederIT extends AbstractIntegrationTest {

	@Autowired
	private StaffSeeder staffSeeder;

	@Autowired
	private DemoDataSeeder demoDataSeeder;

	@Autowired
	private ClaimLifecycleService claimLifecycleService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterAll
	void cleanUp() {
		jdbcTemplate.execute(
				"TRUNCATE TABLE audit_log, claim_decisions, claim_information_requests, claim_documents, claim_assignments, claims, users RESTART IDENTITY CASCADE"
		);
	}

	@Test
	void runningSeederTwiceIsIdempotentAndSkipsEmptyPasswords() {
		// First run already executed automatically at startup via ApplicationRunner under the dev profile.
		List<User> afterFirstRun = userRepository.findAll();
		assertThat(afterFirstRun).hasSize(3);

		User manager = userRepository.findByEmail("manager@example.test").orElseThrow();
		assertThat(manager.getRole()).isEqualTo(UserRole.MANAGER);
		assertThat(manager.isActive()).isTrue();
		assertThat(manager.getPasswordHash()).isNotEqualTo("SeedManagerPass1!");
		assertThat(passwordEncoder.matches("SeedManagerPass1!", manager.getPasswordHash())).isTrue();

		User officer1 = userRepository.findByEmail("officer1@example.test").orElseThrow();
		assertThat(officer1.getRole()).isEqualTo(UserRole.OFFICER);
		assertThat(passwordEncoder.matches("SeedOfficer1Pass!", officer1.getPasswordHash())).isTrue();

		User claimant = userRepository.findByEmail("claimant@example.test").orElseThrow();
		assertThat(claimant.getRole()).isEqualTo(UserRole.CLAIMANT);
		assertThat(passwordEncoder.matches("SeedClaimantPass!", claimant.getPasswordHash())).isTrue();

		// Empty password for officer2 was skipped gracefully without failing startup.
		assertThat(userRepository.findByEmail("officer2@example.test")).isEmpty();

		// Demo claims seeded across statuses via domain services when demo-data=true, and strictly idempotent.
		long initialDemoClaimCount = claimLifecycleService.countAllClaims();
		assertThat(initialDemoClaimCount).isEqualTo(6);

		// Run a second time: both seeders must remain strictly idempotent.
		staffSeeder.run(new DefaultApplicationArguments());
		demoDataSeeder.run(new DefaultApplicationArguments());

		assertThat(claimLifecycleService.countAllClaims()).isEqualTo(initialDemoClaimCount);

		List<User> afterSecondRun = userRepository.findAll();
		assertThat(afterSecondRun).hasSize(3);
		assertThat(userRepository.findByEmail("manager@example.test").orElseThrow().getId())
				.isEqualTo(manager.getId());
		assertThat(userRepository.findByEmail("officer1@example.test").orElseThrow().getId())
				.isEqualTo(officer1.getId());
		assertThat(userRepository.findByEmail("claimant@example.test").orElseThrow().getId())
				.isEqualTo(claimant.getId());
	}
}
