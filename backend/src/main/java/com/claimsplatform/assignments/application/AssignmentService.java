package com.claimsplatform.assignments.application;

import com.claimsplatform.assignments.domain.ClaimAssignment;
import com.claimsplatform.assignments.infrastructure.ClaimAssignmentRepository;
import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.api.dto.ClaimSummaryResponse;
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.claims.application.ClaimService;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.shared.api.PageResponse;
import com.claimsplatform.shared.error.ClaimAlreadyAssignedException;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for the shared assignment queue and claim assignment lifecycle.
 */
@Service
public class AssignmentService {

	private final ClaimService claimService;
	private final ClaimLifecycleService claimLifecycleService;
	private final ClaimAssignmentRepository claimAssignmentRepository;
	private final AuditService auditService;
	private final CurrentUserProvider currentUserProvider;
	private final Clock clock;

	public AssignmentService(
			ClaimService claimService,
			ClaimLifecycleService claimLifecycleService,
			ClaimAssignmentRepository claimAssignmentRepository,
			AuditService auditService,
			CurrentUserProvider currentUserProvider,
			Clock clock
	) {
		this.claimService = claimService;
		this.claimLifecycleService = claimLifecycleService;
		this.claimAssignmentRepository = claimAssignmentRepository;
		this.auditService = auditService;
		this.currentUserProvider = currentUserProvider;
		this.clock = clock;
	}

	/**
	 * ASG-2 / ASG-9: returns the shared queue of PENDING_ASSIGNMENT claims ordered oldest first for officers and managers.
	 */
	@PreAuthorize("hasAnyRole('OFFICER', 'MANAGER')")
	@Transactional(readOnly = true)
	public PageResponse<ClaimSummaryResponse> getSharedQueue(int page, int size, ClaimType type, String market) {
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();
		return claimService.listPendingQueue(page, size, type, market, currentUser);
	}

	/**
	 * ASG-3 / ADR-0005: atomically picks up a PENDING_ASSIGNMENT claim for the authenticated officer with same-tx audit.
	 */
	@PreAuthorize("hasRole('OFFICER')")
	@Transactional
	public ClaimDetailResponse pickUpClaim(Long claimId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Claim assignedClaim = claimLifecycleService.pickUpAtomically(claimId, currentUser.id());

		ClaimAssignment assignment = new ClaimAssignment(
				assignedClaim.getId(),
				currentUser.id(),
				currentUser.id(),
				Instant.now(clock)
		);
		try {
			claimAssignmentRepository.saveAndFlush(assignment);
		} catch (DataIntegrityViolationException ex) {
			throw new ClaimAlreadyAssignedException("Claim " + claimId + " is already assigned to an officer.");
		}

		Map<String, Object> auditDetails = new LinkedHashMap<>();
		auditDetails.put("fromStatus", ClaimStatus.PENDING_ASSIGNMENT.name());
		auditDetails.put("toStatus", ClaimStatus.UNDER_REVIEW.name());
		auditDetails.put("officerId", currentUser.id());
		auditService.record(
				AuditEntityType.CLAIM,
				assignedClaim.getId(),
				AuditAction.CLAIM_ASSIGNED,
				currentUser,
				auditDetails
		);

		return claimService.toClaimDetail(assignedClaim, currentUser);
	}
}
