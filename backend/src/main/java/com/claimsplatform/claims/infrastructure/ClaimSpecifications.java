package com.claimsplatform.claims.infrastructure;

import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import jakarta.persistence.criteria.Predicate;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.jpa.domain.Specification;

/**
 * Composable JPA Specifications for role-scoped claim queries and filters.
 */
public final class ClaimSpecifications {

	private ClaimSpecifications() {
	}

	public static Specification<Claim> withClaimantId(Long claimantId) {
		return (root, query, cb) -> cb.equal(root.get("claimantId"), claimantId);
	}

	public static Specification<Claim> withCurrentOfficerId(Long officerId) {
		return (root, query, cb) -> cb.equal(root.get("currentOfficerId"), officerId);
	}

	public static Specification<Claim> withStatus(ClaimStatus status) {
		return (root, query, cb) -> cb.equal(root.get("status"), status);
	}

	public static Specification<Claim> withStatuses(Collection<ClaimStatus> statuses) {
		return (root, query, cb) -> root.get("status").in(statuses);
	}

	public static Specification<Claim> withClaimType(ClaimType claimType) {
		return (root, query, cb) -> cb.equal(root.get("claimType"), claimType);
	}

	public static Specification<Claim> withMarket(String market) {
		String normalized = market.trim().toUpperCase(Locale.ROOT);
		return (root, query, cb) -> cb.equal(root.get("market"), normalized);
	}

	/**
	 * Matches claims whose reference starts with {@code queryText} (case-insensitive)
	 * or whose claimant belongs to {@code matchingClaimantIds}.
	 */
	public static Specification<Claim> matchingStaffSearch(String queryText, Set<Long> matchingClaimantIds) {
		String lowerQuery = queryText.trim().toLowerCase(Locale.ROOT);
		return (root, query, cb) -> {
			Predicate refStartsWith = cb.equal(
					cb.locate(cb.lower(root.get("claimReference")), lowerQuery),
					1
			);
			if (matchingClaimantIds == null || matchingClaimantIds.isEmpty()) {
				return refStartsWith;
			}
			Predicate claimantMatches = root.get("claimantId").in(matchingClaimantIds);
			return cb.or(refStartsWith, claimantMatches);
		};
	}
}
