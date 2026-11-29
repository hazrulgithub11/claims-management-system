package com.claimsplatform.claims.infrastructure;

import com.claimsplatform.claims.domain.ClaimInformationRequest;
import com.claimsplatform.claims.domain.InformationRequestStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimInformationRequestRepository extends JpaRepository<ClaimInformationRequest, Long> {

	Optional<ClaimInformationRequest> findByClaimIdAndStatus(Long claimId, InformationRequestStatus status);

	List<ClaimInformationRequest> findByClaimIdOrderByRequestedAtAscIdAsc(Long claimId);
}
