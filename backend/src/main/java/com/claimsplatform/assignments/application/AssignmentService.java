package com.claimsplatform.assignments.application;

import com.claimsplatform.assignments.api.dto.ClaimAssignmentResponse;
import com.claimsplatform.assignments.api.dto.ReassignClaimRequest;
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
import com.claimsplatform.shared.api.PersonSummaryResponse;
import com.claimsplatform.shared.error.BadRequestException;
import com.claimsplatform.shared.error.ClaimAlreadyAssignedException;
import com.claimsplatform.shared.error.ConflictException;
import com.claimsplatform.shared.error.ForbiddenOperationException;
import com.claimsplatform.shared.error.InvalidStateTransitionException;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import com.claimsplatform.users.api.dto.OfficerSummaryResponse;
import com.claimsplatform.users.application.UserService;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for the shared assignment queue, pickup, release, reassignment, history, and officer workload list.
 */
@Service
public class AssignmentService {

	public static final String INVALID_REASSIGNMENT_TARGET_CODE = "INVALID_REASSIGNMENT_TARGET";

	private final ClaimService claimService;
	private final ClaimLifecycleService claimLifecycleService;
	private final ClaimAssignmentRepository claimAssignmentRepository;
	private final UserService userService;
	private final AuditService auditService;
	private final CurrentUserProvider currentUserProvider;
	private final Clock clock;

	public AssignmentService(
			ClaimService claimService,
			ClaimLifecycleService claimLifecycleService,
			ClaimAssignmentRepository claimAssignmentRepository,
			UserService userService,
			AuditService auditService,
			CurrentUserProvider currentUserProvider,
			Clock clock
	) {
		this.claimService = claimService;
		this.claimLifecycleService = claimLifecycleService;
		this.claimAssignmentRepository = claimAssignmentRepository;
		this.userService = userService;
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

	/**
	 * ASG-6 / ASG-8: manager reassigns an UNDER_REVIEW or INFORMATION_REQUESTED claim to another active officer atomically.
	 */
	@PreAuthorize("hasRole('MANAGER')")
	@Transactional
	public ClaimDetailResponse reassignClaim(Long claimId, ReassignClaimRequest request) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(request, "request must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Claim existing = claimLifecycleService.getRequiredById(claimId);
		if (!existing.getStatus().allowsReassignment()) {
			throw new InvalidStateTransitionException(
					"Cannot reassign claim in status " + existing.getStatus() + "."
			);
		}

		Long previousOfficerId = existing.getCurrentOfficerId();
		User targetOfficer = userService.findById(request.officerId()).orElse(null);
		if (targetOfficer == null
				|| !targetOfficer.isActive()
				|| targetOfficer.getRole() != UserRole.OFFICER
				|| Objects.equals(targetOfficer.getId(), previousOfficerId)) {
			throw new BadRequestException(
					INVALID_REASSIGNMENT_TARGET_CODE,
					"Target user must be an active officer different from the currently assigned officer."
			);
		}

		Claim reassignedClaim = claimLifecycleService.reassignAtomically(
				claimId,
				previousOfficerId,
				targetOfficer.getId()
		);

		Instant now = Instant.now(clock);
		ClaimAssignment previousActive = claimAssignmentRepository
				.findByClaimIdAndAssignmentStatus(claimId, AssignmentStatus.ACTIVE)
				.orElseThrow(() -> new ConflictException(
						"CONCURRENT_MODIFICATION",
						"Active assignment for claim " + claimId + " was modified concurrently."
				));
		previousActive.markReassigned(request.reason(), now);
		// Flush REASSIGNED status before inserting the new ACTIVE row to satisfy uq_claim_assignments_claim_id_active.
		claimAssignmentRepository.saveAndFlush(previousActive);

		ClaimAssignment newActive = new ClaimAssignment(
				reassignedClaim.getId(),
				targetOfficer.getId(),
				currentUser.id(),
				now
		);
		claimAssignmentRepository.saveAndFlush(newActive);

		Map<String, Object> auditDetails = new LinkedHashMap<>();
		auditDetails.put("fromOfficerId", previousOfficerId);
		auditDetails.put("toOfficerId", targetOfficer.getId());
		auditDetails.put("reason", request.reason());
		auditService.record(
				AuditEntityType.CLAIM,
				reassignedClaim.getId(),
				AuditAction.CLAIM_REASSIGNED,
				currentUser,
				auditDetails
		);

		return claimService.toClaimDetail(reassignedClaim, currentUser);
	}

	/**
	 * ASG-5 / ASG-6: returns full assignment history for a claim, newest first, for managers or eligible officers.
	 */
	@PreAuthorize("hasAnyRole('OFFICER', 'MANAGER')")
	@Transactional(readOnly = true)
	public List<ClaimAssignmentResponse> getAssignmentHistory(Long claimId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();
		claimService.requireReadableClaim(claimId, currentUser);

		List<ClaimAssignment> history = claimAssignmentRepository.findByClaimIdOrderByAssignedAtDescIdDesc(claimId);
		if (history.isEmpty()) {
			return List.of();
		}

		Set<Long> userIds = new LinkedHashSet<>();
		for (ClaimAssignment entry : history) {
			userIds.add(entry.getOfficerId());
			userIds.add(entry.getAssignedBy());
		}
		Map<Long, User> usersById = userService.findAllByIds(userIds);

		return history.stream()
				.map(entry -> new ClaimAssignmentResponse(
						entry.getId(),
						toPersonSummary(entry.getOfficerId(), usersById),
						toPersonSummary(entry.getAssignedBy(), usersById),
						entry.getAssignedAt(),
						entry.getReleasedAt(),
						entry.getReleaseReason(),
						entry.getAssignmentStatus()
				))
				.toList();
	}

	/**
	 * ASG-6 / OQ-09: lists all active officers with their active claim counts for manager reassignment dialogs.
	 */
	@PreAuthorize("hasRole('MANAGER')")
	@Transactional(readOnly = true)
	public List<OfficerSummaryResponse> listActiveOfficers() {
		List<User> officers = userService.findActiveOfficers();
		if (officers.isEmpty()) {
			return List.of();
		}
		List<Long> officerIds = officers.stream().map(User::getId).toList();
		Map<Long, Long> activeCounts = claimLifecycleService.countActiveClaimsByOfficerIds(officerIds);

		return officers.stream()
				.map(officer -> new OfficerSummaryResponse(
						officer.getId(),
						officer.getName(),
						officer.getEmail(),
						activeCounts.getOrDefault(officer.getId(), 0L)
				))
				.toList();
	}

	/**
	 * ASM-3 / ASM-4: marks the active assignment for a claim as COMPLETED when rejected or settled.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void completeActiveAssignment(Long claimId, Instant completedAt) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(completedAt, "completedAt must not be null");
		claimAssignmentRepository.findByClaimIdAndAssignmentStatus(claimId, AssignmentStatus.ACTIVE)
				.ifPresent(active -> {
					active.markCompleted(completedAt);
					claimAssignmentRepository.saveAndFlush(active);
				});
	}

	private PersonSummaryResponse toPersonSummary(Long userId, Map<Long, User> usersById) {
		User user = usersById.get(userId);
		return new PersonSummaryResponse(userId, user != null ? user.getName() : "Unknown user");
	}
}
