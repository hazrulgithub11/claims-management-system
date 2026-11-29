package com.claimsplatform.claims.application;

import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.api.dto.ClaimSummaryResponse;
import com.claimsplatform.claims.api.dto.CreateClaimRequest;
import com.claimsplatform.claims.api.dto.WithdrawClaimRequest;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimReferenceGenerator;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.claims.infrastructure.ClaimRepository;
import com.claimsplatform.claims.infrastructure.ClaimSpecifications;
import com.claimsplatform.shared.api.MoneyFormatter;
import com.claimsplatform.shared.api.PageResponse;
import com.claimsplatform.shared.config.AppProperties;
import com.claimsplatform.shared.error.BadRequestException;
import com.claimsplatform.shared.error.FieldErrorDetail;
import com.claimsplatform.shared.error.ForbiddenOperationException;
import com.claimsplatform.shared.error.NotFoundException;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import com.claimsplatform.users.application.UserService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for claim submission, role-scoped reading, and claimant-initiated lifecycle operations.
 */
@Service
public class ClaimService {

	public static final int MAX_PAGE_SIZE = 100;
	public static final String CLAIM_NOT_ASSIGNED_TO_YOU_CODE = "CLAIM_NOT_ASSIGNED_TO_YOU";

	private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
			"createdAt",
			"updatedAt",
			"incidentDate",
			"estimatedLoss"
	);

	private final ClaimRepository claimRepository;
	private final ClaimLifecycleService claimLifecycleService;
	private final ClaimResponseMapper claimResponseMapper;
	private final UserService userService;
	private final AuditService auditService;
	private final CurrentUserProvider currentUserProvider;
	private final AppProperties appProperties;
	private final Clock clock;

	public ClaimService(
			ClaimRepository claimRepository,
			ClaimLifecycleService claimLifecycleService,
			ClaimResponseMapper claimResponseMapper,
			UserService userService,
			AuditService auditService,
			CurrentUserProvider currentUserProvider,
			AppProperties appProperties,
			Clock clock
	) {
		this.claimRepository = claimRepository;
		this.claimLifecycleService = claimLifecycleService;
		this.claimResponseMapper = claimResponseMapper;
		this.userService = userService;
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
	 * SUB-4 / SUB-10: returns a paginated, role-scoped list of claims with whitelisted sorting and filters.
	 */
	@Transactional(readOnly = true)
	public PageResponse<ClaimSummaryResponse> listClaims(ClaimListFilter filter) {
		Objects.requireNonNull(filter, "filter must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Pageable pageable = buildPageable(filter.page(), filter.size(), parseSort(filter.sort()));
		List<Specification<Claim>> specs = new ArrayList<>();

		if (currentUser.isClaimant()) {
			specs.add(ClaimSpecifications.withClaimantId(currentUser.id()));
		} else if (currentUser.isOfficer()) {
			specs.add(ClaimSpecifications.withCurrentOfficerId(currentUser.id()));
		} else if (currentUser.isManager() && filter.officerId() != null) {
			specs.add(ClaimSpecifications.withCurrentOfficerId(filter.officerId()));
		}

		if (filter.statuses() != null && !filter.statuses().isEmpty()) {
			specs.add(ClaimSpecifications.withStatuses(filter.statuses()));
		}
		if (filter.claimType() != null) {
			specs.add(ClaimSpecifications.withClaimType(filter.claimType()));
		}
		if (filter.market() != null && !filter.market().isBlank()) {
			specs.add(ClaimSpecifications.withMarket(filter.market()));
		}
		if (!currentUser.isClaimant() && filter.query() != null && !filter.query().isBlank()) {
			String trimmedQuery = filter.query().trim();
			Set<Long> matchingClaimants = userService.findIdsByNameContainingIgnoreCase(trimmedQuery);
			specs.add(ClaimSpecifications.matchingStaffSearch(trimmedQuery, matchingClaimants));
		}

		Page<Claim> page = claimRepository.findAll(Specification.allOf(specs), pageable);
		return claimResponseMapper.toSummaryPage(page, currentUser);
	}

	/**
	 * SUB-4 / SUB-10: returns a claim detail view enforcing role-based visibility (404 for other claimant, 403 for other officer).
	 */
	@Transactional(readOnly = true)
	public ClaimDetailResponse getClaim(Long claimId) {
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();
		Claim claim = requireReadableClaim(claimId, currentUser);
		return claimResponseMapper.toDetail(claim, currentUser);
	}

	/**
	 * Loads a claim and verifies the viewer is authorized to read it (reused across modules for history, timeline, documents).
	 */
	@Transactional(readOnly = true)
	public Claim requireReadableClaim(Long claimId, CurrentUser viewer) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(viewer, "viewer must not be null");

		Claim claim = claimLifecycleService.getRequiredById(claimId);
		if (viewer.isClaimant()) {
			if (!Objects.equals(claim.getClaimantId(), viewer.id())) {
				throw new NotFoundException("Claim " + claimId + " not found.");
			}
			return claim;
		}
		if (viewer.isOfficer()) {
			boolean inQueue = claim.getStatus() == ClaimStatus.PENDING_ASSIGNMENT;
			boolean assignedToViewer = Objects.equals(claim.getCurrentOfficerId(), viewer.id());
			if (!inQueue && !assignedToViewer) {
				throw new ForbiddenOperationException(
						CLAIM_NOT_ASSIGNED_TO_YOU_CODE,
						"This claim is not assigned to you."
				);
			}
			return claim;
		}
		return claim;
	}

	/**
	 * WD-1..WD-5: atomically withdraws the authenticated claimant's PENDING_ASSIGNMENT claim with a reason and audit row.
	 */
	@PreAuthorize("hasRole('CLAIMANT')")
	@Transactional
	public ClaimDetailResponse withdrawClaim(Long claimId, WithdrawClaimRequest request) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(request, "request must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Claim withdrawn = claimLifecycleService.withdrawAtomically(claimId, currentUser.id(), request.reason());

		Map<String, Object> auditDetails = new LinkedHashMap<>();
		auditDetails.put("fromStatus", ClaimStatus.PENDING_ASSIGNMENT.name());
		auditDetails.put("toStatus", ClaimStatus.WITHDRAWN.name());
		auditDetails.put("reason", withdrawn.getWithdrawalReason());
		auditService.record(
				AuditEntityType.CLAIM,
				withdrawn.getId(),
				AuditAction.CLAIM_WITHDRAWN,
				currentUser,
				auditDetails
		);

		return claimResponseMapper.toDetail(withdrawn, currentUser);
	}

	/**
	 * ASG-2 / ASG-9: lists PENDING_ASSIGNMENT claims ordered oldest first for the shared staff queue.
	 */
	@Transactional(readOnly = true)
	public PageResponse<ClaimSummaryResponse> listPendingQueue(
			int page,
			int size,
			ClaimType claimType,
			String market,
			CurrentUser viewer
	) {
		Objects.requireNonNull(viewer, "viewer must not be null");
		Sort oldestFirst = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));
		Pageable pageable = buildPageable(page, size, oldestFirst);

		List<Specification<Claim>> specs = new ArrayList<>();
		specs.add(ClaimSpecifications.withStatus(ClaimStatus.PENDING_ASSIGNMENT));
		if (claimType != null) {
			specs.add(ClaimSpecifications.withClaimType(claimType));
		}
		if (market != null && !market.isBlank()) {
			specs.add(ClaimSpecifications.withMarket(market));
		}

		Page<Claim> result = claimRepository.findAll(Specification.allOf(specs), pageable);
		return claimResponseMapper.toSummaryPage(result, viewer);
	}

	/**
	 * Maps an already-loaded claim to {@link ClaimDetailResponse} for the given viewer (used across module boundaries).
	 */
	@Transactional(readOnly = true)
	public ClaimDetailResponse toClaimDetail(Claim claim, CurrentUser viewer) {
		return claimResponseMapper.toDetail(claim, viewer);
	}

	static Pageable buildPageable(int page, int size, Sort sort) {
		List<FieldErrorDetail> errors = new ArrayList<>();
		if (page < 0) {
			errors.add(new FieldErrorDetail("page", "Page index must not be negative"));
		}
		if (size <= 0) {
			errors.add(new FieldErrorDetail("size", "Page size must be at least 1"));
		}
		if (!errors.isEmpty()) {
			throw BadRequestException.validationFailed(errors);
		}
		int cappedSize = Math.min(size, MAX_PAGE_SIZE);
		return PageRequest.of(page, cappedSize, sort);
	}

	static Sort parseSort(String sortParam) {
		if (sortParam == null || sortParam.isBlank()) {
			return Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
		}
		String[] parts = sortParam.split(",", -1);
		if (parts.length > 2) {
			throw BadRequestException.fieldError("sort", "Invalid sort format; expected 'field' or 'field,asc|desc'");
		}
		String field = parts[0].trim();
		if (!ALLOWED_SORT_FIELDS.contains(field)) {
			throw BadRequestException.fieldError(
					"sort",
					"Unsupported sort field '" + field + "'; allowed fields are createdAt, updatedAt, incidentDate, estimatedLoss"
			);
		}
		Sort.Direction direction = Sort.Direction.ASC;
		if (parts.length == 2) {
			String dirRaw = parts[1].trim().toLowerCase(Locale.ROOT);
			if ("desc".equals(dirRaw)) {
				direction = Sort.Direction.DESC;
			} else if ("asc".equals(dirRaw)) {
				direction = Sort.Direction.ASC;
			} else {
				throw BadRequestException.fieldError("sort", "Unsupported sort direction '" + parts[1].trim() + "'");
			}
		}
		return Sort.by(new Sort.Order(direction, field), new Sort.Order(direction, "id"));
	}
}
