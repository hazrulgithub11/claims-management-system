package com.claimsplatform.users.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.claimsplatform.shared.config.AppProperties;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class StaffSeederTest {

	private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-11-29T09:00:00Z"), ZoneOffset.UTC);

	@Test
	void skipsDemoClaimantWhenDemoDataFlagIsFalseAndSkipsBlankPasswords() {
		UserRepository userRepository = mock(UserRepository.class);
		PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);

		AppProperties props = new AppProperties(
				null,
				null,
				null,
				"XA:USD",
				new AppProperties.Seed(
						"  Manager@Example.TEST ",
						"ManagerPass123!",
						"officer1@example.test",
						"",
						"officer2@example.test",
						"Officer2Pass123!",
						false,
						"claimant@example.test",
						"ClaimantPass123!"
				)
		);

		StaffSeeder seeder = new StaffSeeder(props, userRepository, passwordEncoder, FIXED_CLOCK);
		seeder.run(new DefaultApplicationArguments());

		ArgumentCaptor<User> savedCaptor = ArgumentCaptor.forClass(User.class);
		verify(userRepository, times(2)).save(savedCaptor.capture());

		List<User> saved = savedCaptor.getAllValues();
		assertThat(saved)
				.extracting(User::getEmail, User::getRole)
				.containsExactly(
						org.assertj.core.groups.Tuple.tuple("manager@example.test", UserRole.MANAGER),
						org.assertj.core.groups.Tuple.tuple("officer2@example.test", UserRole.OFFICER)
				);
		assertThat(passwordEncoder.matches("ManagerPass123!", saved.get(0).getPasswordHash())).isTrue();
		assertThat(passwordEncoder.matches("Officer2Pass123!", saved.get(1).getPasswordHash())).isTrue();
	}

	@Test
	void skipsExistingAccountWithoutReinserting() {
		UserRepository userRepository = mock(UserRepository.class);
		PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
		when(userRepository.existsByEmail("manager@example.test")).thenReturn(true);

		AppProperties props = new AppProperties(
				null,
				null,
				null,
				"XA:USD",
				new AppProperties.Seed(
						"manager@example.test",
						"ManagerPass123!",
						"",
						"",
						"",
						"",
						false,
						"",
						""
				)
		);

		StaffSeeder seeder = new StaffSeeder(props, userRepository, passwordEncoder, FIXED_CLOCK);
		seeder.run(new DefaultApplicationArguments());

		verify(userRepository, never()).save(any());
		verify(passwordEncoder, never()).encode(any());
	}
}
