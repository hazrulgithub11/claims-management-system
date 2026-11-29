package com.claimsplatform.claims.application;

import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.api.dto.CreateClaimRequest;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimReferenceGenerator;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.infrastructure.ClaimRepository;
import com.claimsplatform.shared.api.MoneyFormatter;
import com.claimsplatform.shared.config.AppProperties;
import com.claimsplatform.shared.error.BadRequestException;
import com.claimsplatform.shared.error.FieldErrorDetail;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for claim submission, reading, and claimant-initiated lifecycle operations.
 */
@Service
public class ClaimService {

	private final ClaimRepository claimRepository;
	private final ClaimLifecycleService claimLifecycleService;
	private final ClaimResponseMapper claimResponseMapper;
	private final AuditService auditService;
	private final CurrentUserProvider currentUserProvider;
	private final AppProperties appProperties;
	private final Clock clock;

	public ClaimService(
			ClaimRepository claimRepository,
			ClaimLifecycleService claimLifecycleService,
			ClaimResponseMapper claimResponseMapper,
			AuditService auditService,
			CurrentUserProvider currentUserProvider,
			AppProperties appProperties,
			Clock clock
	) {
		this.claimRepository = claimRepository;
		this.claimLifecycleService = claimLifecycleService;
		this.claimResponseMapper = claimResponseMapper;
		this.auditService = auditService;
		this.currentUserProvider = currentUserProvider;
		this.appProperties = appProperties;
		this.clock = clock;
	}

	/**
	 * SUB-1..SUB-8: submits a new claim for the authenticated claimant in PENDING_ASSIGNMENT with same-tx audit.
	 */
	@PreAuthorize("hasRole('CLAIMANT')")
	@Transactional
	public ClaimDetailResponse submitClaim(CreateClaimRequest request) {
		Objects.requireNonNull(request, "request must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Map<String, String> configuredMarkets = appProperties.markets();
		String currency = configuredMarkets.get(request.market());
		LocalDate todayUtc = LocalDate.now(clock);

		List<FieldErrorDetail> fieldErrors = new ArrayList<>();
		if (currency == null) {
			fieldErrors.add(new FieldErrorDetail("market", "Market is not in the configured markets list"));
		}
		if (request.incidentDate().isAfter(todayUtc)) {
			fieldErrors.add(new FieldErrorDetail("incidentDate", "Incident date must not be in the future"));
		}
		if (!fieldErrors.isEmpty()) {
			throw BadRequestException.validationFailed(fieldErrors);
		}

		Instant now = Instant.now(clock);
		long sequenceNumber = claimLifecycleService.nextClaimReferenceNumber();
		String claimReference = ClaimReferenceGenerator.format(now, sequenceNumber);
		BigDecimal normalizedLoss = request.estimatedLoss().setScale(2, RoundingMode.HALF_UP);

		Claim claim = new Claim(
				claimReference,
				currentUser.id(),
				request.claimType(),
				request.market(),
				currency,
				request.incidentDate(),
				request.incidentDescription(),
				normalizedLoss,
				now
		);
		Claim saved = claimRepository.saveAndFlush(claim);

		Map<String, Object> auditDetails = new LinkedHashMap<>();
		auditDetails.put("toStatus", ClaimStatus.PENDING_ASSIGNMENT.name());
		auditDetails.put("claimType", saved.getClaimType().name());
		auditDetails.put("estimatedLoss", MoneyFormatter.format(saved.getEstimatedLoss()));
		auditService.record(
				AuditEntityType.CLAIM,
				saved.getId(),
				AuditAction.CLAIM_SUBMITTED,
				currentUser,
				auditDetails
		);

		return claimResponseMapper.toDetail(saved, currentUser);
	}

	/**
	 * Maps an already-loaded claim to {@link ClaimDetailResponse} for the given viewer (used across module boundaries).
	 */
	@Transactional(readOnly = true)
	public ClaimDetailResponse toClaimDetail(Claim claim, CurrentUser viewer) {
		return claimResponseMapper.toDetail(claim, viewer);
	}
}
