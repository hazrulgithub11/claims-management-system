package com.claimsplatform.decisions.application;

import com.claimsplatform.assignments.application.AssignmentService;
import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.claims.application.ClaimService;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.decisions.api.dto.ApproveClaimRequest;
import com.claimsplatform.decisions.api.dto.RejectClaimRequest;
import com.claimsplatform.decisions.api.dto.SettleClaimRequest;
import com.claimsplatform.decisions.domain.ClaimDecision;
import com.claimsplatform.decisions.domain.DecisionMakerRole;
import com.claimsplatform.decisions.infrastructure.ClaimDecisionRepository;
import com.claimsplatform.shared.api.MoneyFormatter;
import com.claimsplatform.shared.error.ForbiddenOperationException;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for claim approval and rejection decisions with manager override support (claim-assessment.md).
 */
@Service
public class DecisionService {

	private final ClaimLifecycleService claimLifecycleService;
	private final ClaimService claimService;
	private final AssignmentService assignmentService;
	private final ClaimDecisionRepository claimDecisionRepository;
	private final AuditService auditService;
	private final CurrentUserProvider currentUserProvider;
	private final Clock clock;

	public DecisionService(
			ClaimLifecycleService claimLifecycleService,
			ClaimService claimService,
			AssignmentService assignmentService,
			ClaimDecisionRepository claimDecisionRepository,
			AuditService auditService,
			CurrentUserProvider currentUserProvider,
			Clock clock
	) {
		this.claimLifecycleService = claimLifecycleService;
		this.claimService = claimService;
		this.assignmentService = assignmentService;
		this.claimDecisionRepository = claimDecisionRepository;
		this.auditService = auditService;
		this.currentUserProvider = currentUserProvider;
		this.clock = clock;
	}

	/**
	 * ASM-3 / ASM-4 / OQ-01 / OQ-02: approves a claim with settlement amount for the assigned officer or any manager.
	 */
	@PreAuthorize("hasAnyRole('OFFICER', 'MANAGER')")
	@Transactional
	public ClaimDetailResponse approveClaim(Long claimId, ApproveClaimRequest request) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(request, "request must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Claim existing = claimLifecycleService.getRequiredById(claimId);
		verifyOfficerAssignmentIfOfficer(existing, currentUser);

		ClaimStatus previousStatus = existing.getStatus();
		Claim approvedClaim = claimLifecycleService.approve(claimId, request.settlementAmount(), currentUser.role());

		Optional<Long> closedRequestId = previousStatus == ClaimStatus.INFORMATION_REQUESTED
				? claimLifecycleService.closeOpenInformationRequestIfPresent(claimId)
				: Optional.empty();

		Instant now = Instant.now(clock);
		DecisionMakerRole makerRole = toDecisionMakerRole(currentUser);
		ClaimDecision decision = ClaimDecision.approved(
				claimId,
				approvedClaim.getSettlementAmount(),
				request.note(),
				currentUser.id(),
				makerRole,
				now
		);
		claimDecisionRepository.saveAndFlush(decision);

		Map<String, Object> auditDetails = new LinkedHashMap<>();
		auditDetails.put("fromStatus", previousStatus.name());
		auditDetails.put("toStatus", ClaimStatus.APPROVED.name());
		auditDetails.put("settlementAmount", MoneyFormatter.format(approvedClaim.getSettlementAmount()));
		auditDetails.put("decidedByRole", makerRole.name());
		if (request.note() != null) {
			auditDetails.put("note", request.note());
		}
		if (closedRequestId.isPresent()) {
			auditDetails.put("closedRequestId", closedRequestId.get());
			auditDetails.put("closedByDecision", true);
		}
		if (currentUser.isManager()) {
			auditDetails.put("override", true);
		}
		auditService.record(
				AuditEntityType.CLAIM,
				claimId,
				AuditAction.CLAIM_APPROVED,
				currentUser,
				auditDetails
		);

		return claimService.toClaimDetail(approvedClaim, currentUser);
	}

	/**
	 * ASM-3 / ASM-4 / OQ-01 / OQ-12: rejects a claim with mandatory reason, completing any active assignment.
	 */
	@PreAuthorize("hasAnyRole('OFFICER', 'MANAGER')")
	@Transactional
	public ClaimDetailResponse rejectClaim(Long claimId, RejectClaimRequest request) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(request, "request must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Claim existing = claimLifecycleService.getRequiredById(claimId);
		verifyOfficerAssignmentIfOfficer(existing, currentUser);

		ClaimStatus previousStatus = existing.getStatus();
		Claim rejectedClaim = claimLifecycleService.reject(claimId, currentUser.role());

		Optional<Long> closedRequestId = previousStatus == ClaimStatus.INFORMATION_REQUESTED
				? claimLifecycleService.closeOpenInformationRequestIfPresent(claimId)
				: Optional.empty();

		Instant now = Instant.now(clock);
		assignmentService.completeActiveAssignment(claimId, now);

		DecisionMakerRole makerRole = toDecisionMakerRole(currentUser);
		ClaimDecision decision = ClaimDecision.rejected(
				claimId,
				request.reason(),
				currentUser.id(),
				makerRole,
				now
		);
		claimDecisionRepository.saveAndFlush(decision);

		Map<String, Object> auditDetails = new LinkedHashMap<>();
		auditDetails.put("fromStatus", previousStatus.name());
		auditDetails.put("toStatus", ClaimStatus.REJECTED.name());
		auditDetails.put("reason", request.reason());
		auditDetails.put("decidedByRole", makerRole.name());
		if (closedRequestId.isPresent()) {
			auditDetails.put("closedRequestId", closedRequestId.get());
			auditDetails.put("closedByDecision", true);
		}
		if (currentUser.isManager()) {
			auditDetails.put("override", true);
		}
		auditService.record(
				AuditEntityType.CLAIM,
				claimId,
				AuditAction.CLAIM_REJECTED,
				currentUser,
				auditDetails
		);

		return claimService.toClaimDetail(rejectedClaim, currentUser);
	}

	/**
	 * ASM-3 / ASM-5 / OQ-02: assigned officer marks an APPROVED claim as SETTLED without altering settlementAmount.
	 */
	@PreAuthorize("hasRole('OFFICER')")
	@Transactional
	public ClaimDetailResponse settleClaim(Long claimId, SettleClaimRequest request) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Claim existing = claimLifecycleService.getRequiredById(claimId);
		verifyOfficerAssignmentIfOfficer(existing, currentUser);

		Claim settledClaim = claimLifecycleService.settle(claimId, currentUser.id());
		assignmentService.completeActiveAssignment(claimId, settledClaim.getSettledAt());

		String note = request != null ? request.note() : null;
		Map<String, Object> auditDetails = new LinkedHashMap<>();
		auditDetails.put("fromStatus", ClaimStatus.APPROVED.name());
		auditDetails.put("toStatus", ClaimStatus.SETTLED.name());
		auditDetails.put("settlementAmount", MoneyFormatter.format(settledClaim.getSettlementAmount()));
		auditDetails.put("currency", settledClaim.getCurrency());
		if (note != null) {
			auditDetails.put("note", note);
		}
		auditService.record(
				AuditEntityType.CLAIM,
				claimId,
				AuditAction.CLAIM_SETTLED,
				currentUser,
				auditDetails
		);

		return claimService.toClaimDetail(settledClaim, currentUser);
	}

	private void verifyOfficerAssignmentIfOfficer(Claim claim, CurrentUser currentUser) {
		if (currentUser.isOfficer()
				&& claim.getCurrentOfficerId() != null
				&& !Objects.equals(claim.getCurrentOfficerId(), currentUser.id())) {
			throw new ForbiddenOperationException(
					ClaimService.CLAIM_NOT_ASSIGNED_TO_YOU_CODE,
					"This claim is not assigned to you."
			);
		}
	}

	private DecisionMakerRole toDecisionMakerRole(CurrentUser currentUser) {
		return currentUser.isManager() ? DecisionMakerRole.MANAGER : DecisionMakerRole.OFFICER;
	}
}
