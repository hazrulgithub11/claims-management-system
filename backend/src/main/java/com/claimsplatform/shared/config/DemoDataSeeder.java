package com.claimsplatform.shared.config;

import com.claimsplatform.assignments.application.AssignmentService;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.api.dto.CreateClaimRequest;
import com.claimsplatform.claims.api.dto.RequestInformationRequest;
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.claims.application.ClaimService;
import com.claimsplatform.claims.application.InformationRequestService;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.decisions.api.dto.ApproveClaimRequest;
import com.claimsplatform.decisions.api.dto.RejectClaimRequest;
import com.claimsplatform.decisions.api.dto.SettleClaimRequest;
import com.claimsplatform.decisions.application.DecisionService;
import com.claimsplatform.users.application.UserService;
import com.claimsplatform.users.domain.User;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Optional, idempotent dev-only seeder that populates sample claims across statuses through
 * the real application services when {@code APP_SEED_DEMO_DATA=true} (ADR-0009, ticket 004/036).
 */
@Component
@Profile("dev")
@Order(2)
public class DemoDataSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

	private final AppProperties appProperties;
	private final UserService userService;
	private final ClaimLifecycleService claimLifecycleService;
	private final ClaimService claimService;
	private final AssignmentService assignmentService;
	private final InformationRequestService informationRequestService;
	private final DecisionService decisionService;
	private final Clock clock;

	public DemoDataSeeder(
			AppProperties appProperties,
			UserService userService,
			ClaimLifecycleService claimLifecycleService,
			ClaimService claimService,
			AssignmentService assignmentService,
			InformationRequestService informationRequestService,
			DecisionService decisionService,
			Clock clock
	) {
		this.appProperties = appProperties;
		this.userService = userService;
		this.claimLifecycleService = claimLifecycleService;
		this.claimService = claimService;
		this.assignmentService = assignmentService;
		this.informationRequestService = informationRequestService;
		this.decisionService = decisionService;
		this.clock = clock;
	}

	@Override
	public void run(ApplicationArguments args) {
		AppProperties.Seed seed = appProperties.seed();
		if (seed == null || !seed.demoData()) {
			return;
		}
		if (claimLifecycleService.countAllClaims() > 0) {
			log.debug("Claims already exist; skipping demo claims seeding");
			return;
		}

		List<String> marketCodes = new ArrayList<>(appProperties.markets().keySet());
		if (marketCodes.isEmpty()) {
			log.warn("Skipping demo claims seeding: no markets configured in APP_MARKETS");
			return;
		}

		Optional<User> demoClaimantOpt = findSeededUser(seed.demoClaimantEmail());
		if (demoClaimantOpt.isEmpty()) {
			log.warn("Skipping demo claims seeding: demo claimant account is not present");
			return;
		}
		User claimant = demoClaimantOpt.get();
		Optional<User> officer1Opt = findSeededUser(seed.officer1Email());
		Optional<User> managerOpt = findSeededUser(seed.managerEmail());

		String marketA = marketCodes.get(0);
		String marketB = marketCodes.size() > 1 ? marketCodes.get(1) : marketA;
		LocalDate todayUtc = LocalDate.now(clock);

		// 1. PENDING_ASSIGNMENT — waiting in shared queue
		runAs(claimant, () -> claimService.submitClaim(new CreateClaimRequest(
				ClaimType.MOTOR,
				marketA,
				todayUtc.minusDays(2),
				"Rear bumper and taillight damaged in low-speed parking collision.",
				new BigDecimal("1850.00")
		)));

		if (officer1Opt.isEmpty()) {
			log.info("Seeded 1 pending demo claim (no seeded officer available for further transitions)");
			return;
		}
		User officer1 = officer1Opt.get();

		// 2. UNDER_REVIEW — actively assigned to Officer 1
		ClaimDetailResponse underReview = runAs(claimant, () -> claimService.submitClaim(new CreateClaimRequest(
				ClaimType.PROPERTY,
				marketB,
				todayUtc.minusDays(5),
				"Burst kitchen pipe caused cabinet and flooring water damage.",
				new BigDecimal("4200.00")
		)));
		runAs(officer1, () -> assignmentService.pickUpClaim(underReview.id()));

		// 3. INFORMATION_REQUESTED — awaiting claimant response
		ClaimDetailResponse infoRequested = runAs(claimant, () -> claimService.submitClaim(new CreateClaimRequest(
				ClaimType.MOTOR,
				marketA,
				todayUtc.minusDays(7),
				"Windshield cracked by road debris on highway commute.",
				new BigDecimal("950.00")
		)));
		runAs(officer1, () -> assignmentService.pickUpClaim(infoRequested.id()));
		runAs(officer1, () -> informationRequestService.requestInformation(
				infoRequested.id(),
				new RequestInformationRequest("Please upload the repair workshop quotation and clear windshield photos.")
		));

		// 4. APPROVED — approved, awaiting settlement
		ClaimDetailResponse approved = runAs(claimant, () -> claimService.submitClaim(new CreateClaimRequest(
				ClaimType.PROPERTY,
				marketA,
				todayUtc.minusDays(10),
				"Storm wind tore roof shingles and damaged attic insulation.",
				new BigDecimal("6400.00")
		)));
		runAs(officer1, () -> assignmentService.pickUpClaim(approved.id()));
		runAs(officer1, () -> decisionService.approveClaim(
				approved.id(),
				new ApproveClaimRequest(new BigDecimal("5900.00"), "Verified against contractor inspection report.")
		));

		// 5. SETTLED — completed lifecycle for reporting metrics
		ClaimDetailResponse settled = runAs(claimant, () -> claimService.submitClaim(new CreateClaimRequest(
				ClaimType.MOTOR,
				marketB,
				todayUtc.minusDays(14),
				"Side mirror and door panel scraped in multi-storey garage.",
				new BigDecimal("2300.00")
		)));
		runAs(officer1, () -> assignmentService.pickUpClaim(settled.id()));
		runAs(officer1, () -> decisionService.approveClaim(
				settled.id(),
				new ApproveClaimRequest(new BigDecimal("2150.00"), "Approved standard repair invoice.")
		));
		runAs(officer1, () -> decisionService.settleClaim(
				settled.id(),
				new SettleClaimRequest("Settlement recorded for demo walkthrough.")
		));

		// 6. REJECTED — optional manager decision if manager account is configured
		if (managerOpt.isPresent()) {
			User manager = managerOpt.get();
			ClaimDetailResponse rejected = runAs(claimant, () -> claimService.submitClaim(new CreateClaimRequest(
					ClaimType.PROPERTY,
					marketA,
					todayUtc.minusDays(12),
					"Routine wear and tear on exterior garden fence panels.",
					new BigDecimal("1200.00")
			)));
			runAs(officer1, () -> assignmentService.pickUpClaim(rejected.id()));
			runAs(manager, () -> decisionService.rejectClaim(
					rejected.id(),
					new RejectClaimRequest("Excluded under policy terms: gradual wear and tear is not covered.")
			));
		}

		log.info("Seeded {} demo claims across lifecycle statuses via domain services", claimLifecycleService.countAllClaims());
	}

	private Optional<User> findSeededUser(String rawEmail) {
		if (rawEmail == null || rawEmail.isBlank()) {
			return Optional.empty();
		}
		return userService.findByEmail(User.normalizeEmail(rawEmail));
	}

	private <T> T runAs(User user, Supplier<T> action) {
		SecurityContext previous = SecurityContextHolder.getContext();
		try {
			Instant now = Instant.now(clock);
			Jwt jwt = Jwt.withTokenValue("dev-seeder-token")
					.header("alg", "none")
					.subject(String.valueOf(user.getId()))
					.issuer(appProperties.jwt().issuer())
					.issuedAt(now)
					.expiresAt(now.plusSeconds(300))
					.claim("email", user.getEmail())
					.claim("name", user.getName())
					.claim("roles", List.of(user.getRole().name()))
					.build();
			JwtAuthenticationToken auth = new JwtAuthenticationToken(
					jwt,
					List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
			);
			SecurityContext context = SecurityContextHolder.createEmptyContext();
			context.setAuthentication(auth);
			SecurityContextHolder.setContext(context);
			return action.get();
		} finally {
			SecurityContextHolder.setContext(previous);
		}
	}
}
