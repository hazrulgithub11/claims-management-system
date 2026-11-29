package com.claimsplatform.claims.application;

import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimInformationRequest;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.InformationRequestStatus;
import com.claimsplatform.claims.infrastructure.ClaimInformationRequestRepository;
import com.claimsplatform.claims.infrastructure.ClaimRepository;
import com.claimsplatform.shared.error.ClaimAlreadyAssignedException;
import com.claimsplatform.shared.error.ConflictException;
import com.claimsplatform.shared.error.InvalidStateTransitionException;
import com.claimsplatform.shared.error.NotFoundException;
import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sole public application service through which other modules read and change claim lifecycle state
 * (architecture.md §3.2 rule 3, ADR-0011).
 */
@Service
public class ClaimLifecycleService {

	private static final Set<ClaimStatus> ALREADY_ASSIGNED_STATUSES = EnumSet.of(
			ClaimStatus.UNDER_REVIEW,
			ClaimStatus.INFORMATION_REQUESTED,
			ClaimStatus.APPROVED
	);

	private static final Set<ClaimStatus> REASSIGNABLE_STATUSES = EnumSet.of(
			ClaimStatus.UNDER_REVIEW,
			ClaimStatus.INFORMATION_REQUESTED
	);

	private final ClaimRepository claimRepository;
	private final ClaimInformationRequestRepository informationRequestRepository;
	private final Clock clock;

	public ClaimLifecycleService(
			ClaimRepository claimRepository,
			ClaimInformationRequestRepository informationRequestRepository,
			Clock clock
	) {
		this.claimRepository = claimRepository;
		this.informationRequestRepository = informationRequestRepository;
		this.clock = clock;
	}

	/**
	 * Loads a claim by id or throws 404 CLAIM_NOT_FOUND.
	 */
	@Transactional(readOnly = true)
	public Claim getRequiredById(Long claimId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		return claimRepository.findById(claimId)
				.orElseThrow(() -> new NotFoundException("Claim " + claimId + " not found."));
	}

	/**
	 * Reserves the next sequence value from {@code claim_reference_seq} for reference generation.
	 */
	@Transactional
	public long nextClaimReferenceNumber() {
		return claimRepository.nextClaimReferenceNumber();
	}

	/**
	 * Counts all claims in the database (used by the optional dev demo-data seeder for idempotency).
	 */
	@Transactional(readOnly = true)
	public long countAllClaims() {
		return claimRepository.count();
	}

	/**
	 * Counts active (undecided or approved-not-settled) claims currently assigned to an officer.
	 */
	@Transactional(readOnly = true)
	public long countActiveClaimsForOfficer(Long officerId) {
		Objects.requireNonNull(officerId, "officerId must not be null");
		return claimRepository.countByCurrentOfficerIdAndStatusIn(officerId, ALREADY_ASSIGNED_STATUSES);
	}

	/**
	 * Batch-counts active (UNDER_REVIEW, INFORMATION_REQUESTED, APPROVED) claims per officer id.
	 */
	@Transactional(readOnly = true)
	public Map<Long, Long> countActiveClaimsByOfficerIds(Collection<Long> officerIds) {
		if (officerIds == null || officerIds.isEmpty()) {
			return Map.of();
		}
		Map<Long, Long> counts = new LinkedHashMap<>();
		for (ClaimRepository.OfficerClaimCount row : claimRepository.countActiveClaimsByOfficerIds(
				officerIds,
				ALREADY_ASSIGNED_STATUSES
		)) {
			counts.put(row.getOfficerId(), row.getClaimCount());
		}
		return counts;
	}

	/**
	 * ADR-0005: atomically picks up a PENDING_ASSIGNMENT claim for an officer; loses race with 409.
	 */
	@Transactional
	public Claim pickUpAtomically(Long claimId, Long officerId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(officerId, "officerId must not be null");

		int updated = claimRepository.atomicPickUp(
				claimId,
				ClaimStatus.PENDING_ASSIGNMENT,
				ClaimStatus.UNDER_REVIEW,
				officerId,
				Instant.now(clock)
		);
		if (updated == 1) {
			return getRequiredById(claimId);
		}

		Claim existing = getRequiredById(claimId);
		if (ALREADY_ASSIGNED_STATUSES.contains(existing.getStatus())) {
			throw new ClaimAlreadyAssignedException("Claim " + claimId + " is already assigned to an officer.");
		}
		throw new InvalidStateTransitionException(
				"Cannot pick up claim in status " + existing.getStatus() + "."
		);
	}

	/**
	 * WD-1 / WD-2: atomically withdraws a claimant's PENDING_ASSIGNMENT claim without racing against pickup.
	 */
	@Transactional
	public Claim withdrawAtomically(Long claimId, Long claimantId, String reason) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(claimantId, "claimantId must not be null");
		Objects.requireNonNull(reason, "reason must not be null");

		Instant now = Instant.now(clock);
		int updated = claimRepository.atomicWithdraw(
				claimId,
				claimantId,
				ClaimStatus.PENDING_ASSIGNMENT,
				ClaimStatus.WITHDRAWN,
				reason.trim(),
				now,
				now
		);
		if (updated == 1) {
			return getRequiredById(claimId);
		}

		Claim existing = getRequiredById(claimId);
		if (!Objects.equals(existing.getClaimantId(), claimantId)) {
			throw new NotFoundException("Claim " + claimId + " not found.");
		}
		throw new InvalidStateTransitionException(
				"Cannot withdraw claim in status " + existing.getStatus() + "."
		);
	}

	/**
	 * ASG-5 / ASG-7: transitions an UNDER_REVIEW claim back to PENDING_ASSIGNMENT and clears currentOfficerId.
	 */
	@Transactional
	public Claim release(Long claimId) {
		Claim claim = getRequiredById(claimId);
		claim.release(Instant.now(clock));
		return claimRepository.saveAndFlush(claim);
	}

	/**
	 * ASG-6 / ASG-8: concurrency-safe reassignment between officers keeping status unchanged.
	 */
	@Transactional
	public Claim reassignAtomically(Long claimId, Long expectedCurrentOfficerId, Long newOfficerId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(expectedCurrentOfficerId, "expectedCurrentOfficerId must not be null");
		Objects.requireNonNull(newOfficerId, "newOfficerId must not be null");

		Claim existing = getRequiredById(claimId);
		if (!existing.getStatus().allowsReassignment()) {
			throw new InvalidStateTransitionException(
					"Cannot reassign claim in status " + existing.getStatus() + "."
			);
		}

		int updated = claimRepository.atomicReassign(
				claimId,
				expectedCurrentOfficerId,
				newOfficerId,
				REASSIGNABLE_STATUSES,
				Instant.now(clock)
		);
		if (updated == 0) {
			throw new ConflictException(
					"CONCURRENT_MODIFICATION",
					"The claim was modified by another request. Please refresh and try again."
			);
		}
		return getRequiredById(claimId);
	}

	/**
	 * ASM-3: transitions an UNDER_REVIEW claim to INFORMATION_REQUESTED.
	 */
	@Transactional
	public Claim requestInformation(Long claimId) {
		Claim claim = getRequiredById(claimId);
		claim.requestInformation(Instant.now(clock));
		return claimRepository.saveAndFlush(claim);
	}

	/**
	 * ASM-2: transitions an INFORMATION_REQUESTED claim back to UNDER_REVIEW after claimant response.
	 */
	@Transactional
	public Claim provideInformation(Long claimId) {
		Claim claim = getRequiredById(claimId);
		claim.provideInformation(Instant.now(clock));
		return claimRepository.saveAndFlush(claim);
	}

	/**
	 * OQ-01: closes any OPEN information request on a claim (used when a manager decides while waiting for info).
	 */
	@Transactional
	public Optional<Long> closeOpenInformationRequestIfPresent(Long claimId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Optional<ClaimInformationRequest> openRequest = informationRequestRepository
				.findByClaimIdAndStatus(claimId, InformationRequestStatus.OPEN);
		if (openRequest.isEmpty()) {
			return Optional.empty();
		}
		ClaimInformationRequest request = openRequest.get();
		request.close();
		informationRequestRepository.saveAndFlush(request);
		return Optional.of(request.getId());
	}

	/**
	 * ASM-3 / ASM-4 / OQ-01 / OQ-02: approves a claim with settlement amount according to role transition rules.
	 */
	@Transactional
	public Claim approve(Long claimId, BigDecimal settlementAmount, UserRole actorRole) {
		Claim claim = getRequiredById(claimId);
		claim.approve(settlementAmount, actorRole, Instant.now(clock));
		return claimRepository.saveAndFlush(claim);
	}

	/**
	 * ASM-3 / ASM-4 / OQ-01: rejects a claim according to role transition rules.
	 */
	@Transactional
	public Claim reject(Long claimId, UserRole actorRole) {
		Claim claim = getRequiredById(claimId);
		claim.reject(actorRole, Instant.now(clock));
		return claimRepository.saveAndFlush(claim);
	}

	/**
	 * ASM-3 / OQ-02: marks an APPROVED claim as SETTLED without modifying settlementAmount.
	 */
	@Transactional
	public Claim settle(Long claimId, Long officerId) {
		Claim claim = getRequiredById(claimId);
		claim.settle(officerId, Instant.now(clock));
		return claimRepository.saveAndFlush(claim);
	}
}
