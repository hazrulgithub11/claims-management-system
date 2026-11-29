package com.claimsplatform.assignments.infrastructure;

import com.claimsplatform.assignments.domain.AssignmentStatus;
import com.claimsplatform.assignments.domain.ClaimAssignment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimAssignmentRepository extends JpaRepository<ClaimAssignment, Long> {

	Optional<ClaimAssignment> findByClaimIdAndAssignmentStatus(Long claimId, AssignmentStatus assignmentStatus);

	List<ClaimAssignment> findByClaimIdOrderByAssignedAtDescIdDesc(Long claimId);

	long countByClaimIdAndAssignmentStatus(Long claimId, AssignmentStatus assignmentStatus);
}
