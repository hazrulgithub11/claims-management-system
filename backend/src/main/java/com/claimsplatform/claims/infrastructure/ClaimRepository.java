package com.claimsplatform.claims.infrastructure;

import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClaimRepository extends JpaRepository<Claim, Long>, JpaSpecificationExecutor<Claim> {

	Optional<Claim> findByClaimReference(String claimReference);

	long countByCurrentOfficerIdAndStatusIn(Long currentOfficerId, Collection<ClaimStatus> statuses);

	@Query("""
			SELECT c.currentOfficerId AS officerId, COUNT(c) AS claimCount
			  FROM Claim c
			 WHERE c.currentOfficerId IN :officerIds
			   AND c.status IN :statuses
			 GROUP BY c.currentOfficerId
			""")
	List<OfficerClaimCount> countActiveClaimsByOfficerIds(
			@Param("officerIds") Collection<Long> officerIds,
			@Param("statuses") Collection<ClaimStatus> statuses
	);

	interface OfficerClaimCount {
		Long getOfficerId();

		long getClaimCount();
	}

	@Query(value = "SELECT nextval('claim_reference_seq')", nativeQuery = true)
	long nextClaimReferenceNumber();

	/**
	 * ADR-0005: atomic conditional pickup update so two concurrent officers can never both win.
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE Claim c
			   SET c.status = :targetStatus,
			       c.currentOfficerId = :officerId,
			       c.version = c.version + 1,
			       c.updatedAt = :updatedAt
			 WHERE c.id = :claimId
			   AND c.status = :expectedStatus
			   AND c.currentOfficerId IS NULL
			""")
	int atomicPickUp(
			@Param("claimId") Long claimId,
			@Param("expectedStatus") ClaimStatus expectedStatus,
			@Param("targetStatus") ClaimStatus targetStatus,
			@Param("officerId") Long officerId,
			@Param("updatedAt") Instant updatedAt
	);

	/**
	 * WD-2 / claim-withdrawal.md §5: atomic conditional withdraw preventing race against concurrent pickup.
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE Claim c
			   SET c.status = :targetStatus,
			       c.withdrawalReason = :reason,
			       c.withdrawnAt = :withdrawnAt,
			       c.version = c.version + 1,
			       c.updatedAt = :updatedAt
			 WHERE c.id = :claimId
			   AND c.claimantId = :claimantId
			   AND c.status = :expectedStatus
			""")
	int atomicWithdraw(
			@Param("claimId") Long claimId,
			@Param("claimantId") Long claimantId,
			@Param("expectedStatus") ClaimStatus expectedStatus,
			@Param("targetStatus") ClaimStatus targetStatus,
			@Param("reason") String reason,
			@Param("withdrawnAt") Instant withdrawnAt,
			@Param("updatedAt") Instant updatedAt
	);

	/**
	 * ASG-8 / claim-assignment.md §5: concurrency-safe conditional reassignment update.
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE Claim c
			   SET c.currentOfficerId = :newOfficerId,
			       c.version = c.version + 1,
			       c.updatedAt = :updatedAt
			 WHERE c.id = :claimId
			   AND c.currentOfficerId = :expectedCurrentOfficerId
			   AND c.status IN :allowedStatuses
			""")
	int atomicReassign(
			@Param("claimId") Long claimId,
			@Param("expectedCurrentOfficerId") Long expectedCurrentOfficerId,
			@Param("newOfficerId") Long newOfficerId,
			@Param("allowedStatuses") Collection<ClaimStatus> allowedStatuses,
			@Param("updatedAt") Instant updatedAt
	);
}
