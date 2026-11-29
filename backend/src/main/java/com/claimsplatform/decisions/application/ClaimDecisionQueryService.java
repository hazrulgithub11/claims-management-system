package com.claimsplatform.decisions.application;

import com.claimsplatform.decisions.domain.ClaimDecision;
import com.claimsplatform.decisions.infrastructure.ClaimDecisionRepository;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only query boundary for claim decisions so other modules (e.g. {@code claims}) can enrich detail views
 * without accessing {@link ClaimDecisionRepository} directly or creating a circular bean dependency.
 */
@Service
public class ClaimDecisionQueryService {

	private final ClaimDecisionRepository claimDecisionRepository;

	public ClaimDecisionQueryService(ClaimDecisionRepository claimDecisionRepository) {
		this.claimDecisionRepository = claimDecisionRepository;
	}

	/**
	 * Returns the latest decision recorded for a claim, if any.
	 */
	@Transactional(readOnly = true)
	public Optional<ClaimDecision> findLatestForClaim(Long claimId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		return claimDecisionRepository.findTopByClaimIdOrderByDecidedAtDescIdDesc(claimId);
	}
}
