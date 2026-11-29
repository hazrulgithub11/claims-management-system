package com.claimsplatform.claims.application;

import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import java.util.List;

public record ClaimListFilter(
		int page,
		int size,
		String sort,
		List<ClaimStatus> statuses,
		ClaimType claimType,
		String market,
		String query,
		Long officerId,
		String scope
) {
}
