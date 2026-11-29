package com.claimsplatform.assignments.application;

import com.claimsplatform.assignments.api.dto.ReleaseClaimRequest;
import com.claimsplatform.assignments.domain.AssignmentStatus;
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
import com.claimsplatform.shared.error.ConflictException;
import com.claimsplatform.shared.error.ForbiddenOperationException;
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

	/**
	 * ASG-5 / ASG-7 / OQ-03: releases the authenticated officer's UNDER_REVIEW claim back to PENDING_ASSIGNMENT with reason and audit.
	 */
	@PreAuthorize("hasRole('OFFICER')")
	@Transactional
	public ClaimDetailResponse releaseClaim(Long claimId, ReleaseClaimRequest request) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(request, "request must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Claim existing = claimLifecycleService.getRequiredById(claimId);
		if (existing.getCurrentOfficerId() != null && !Objects.equals(existing.getCurrentOfficerId(), currentUser.id())) {
			throw new ForbiddenOperationException(
					ClaimService.CLAIM_NOT_ASSIGNED_TO_YOU_CODE,
					"This claim is not assigned to you."
			);
		}

		Claim releasedClaim = claimLifecycleService.release(claimId);

		Instant now = Instant.now(clock);
		ClaimAssignment activeAssignment = claimAssignmentRepository
				.findByClaimIdAndAssignmentStatus(claimId, AssignmentStatus.ACTIVE)
				.orElseThrow(() -> new ConflictException(
						"CONCURRENT_MODIFICATION",
						"Active assignment for claim " + claimId + " was modified concurrently."
				));
		activeAssignment.markReleased(request.reason(), now);
		claimAssignmentRepository.saveAndFlush(activeAssignment);

		Map<String, Object> auditDetails = new LinkedHashMap<>();
		auditDetails.put("fromStatus", ClaimStatus.UNDER_REVIEW.name());
		auditDetails.put("toStatus", ClaimStatus.PENDING_ASSIGNMENT.name());
		auditDetails.put("officerId", currentUser.id());
		auditDetails.put("reason", request.reason());
		auditService.record(
				AuditEntityType.CLAIM,
				releasedClaim.getId(),
				AuditAction.CLAIM_RELEASED,
				currentUser,
				auditDetails
		);

		return claimService.toClaimDetail(releasedClaim, currentUser);
	}
}
