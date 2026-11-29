package com.claimsplatform.documents.infrastructure;

import com.claimsplatform.documents.domain.ClaimDocument;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimDocumentRepository extends JpaRepository<ClaimDocument, Long> {

	long countByClaimId(Long claimId);

	List<ClaimDocument> findByClaimIdOrderByUploadedAtAscIdAsc(Long claimId);

	Optional<ClaimDocument> findByIdAndClaimId(Long id, Long claimId);

	List<ClaimDocument> findByClaimIdAndIdIn(Long claimId, Collection<Long> ids);

	List<ClaimDocument> findByInformationRequestIdInOrderByUploadedAtAscIdAsc(Collection<Long> informationRequestIds);
}
