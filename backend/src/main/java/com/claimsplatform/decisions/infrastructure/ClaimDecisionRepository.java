package com.claimsplatform.decisions.infrastructure;

import com.claimsplatform.decisions.domain.ClaimDecision;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimDecisionRepository extends JpaRepository<ClaimDecision, Long> {

	Optional<ClaimDecision> findTopByClaimIdOrderByDecidedAtDescIdDesc(Long claimId);

	List<ClaimDecision> findByClaimIdOrderByDecidedAtAscIdAsc(Long claimId);
}
