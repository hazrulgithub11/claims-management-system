package com.claimsplatform.claims.application;

import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.api.dto.ClaimSummaryResponse;
import com.claimsplatform.claims.domain.AllowedActionsCalculator;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.shared.api.MoneyFormatter;
import com.claimsplatform.shared.api.PageResponse;
import com.claimsplatform.shared.api.PersonSummaryResponse;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.users.application.UserService;
import com.claimsplatform.users.domain.User;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

/**
 * Maps {@link Claim} aggregates to API response DTOs with role-aware masking (OQ-10) and {@code allowedActions}.
 */
@Component
public class ClaimResponseMapper {

	public static final String MASKED_OFFICER_NAME = "Claims officer";

	private final UserService userService;

	public ClaimResponseMapper(UserService userService) {
		this.userService = userService;
	}

	public ClaimDetailResponse toDetail(Claim claim, CurrentUser viewer) {
		Objects.requireNonNull(claim, "claim must not be null");
		Objects.requireNonNull(viewer, "viewer must not be null");

		Set<Long> userIds = new LinkedHashSet<>();
		userIds.add(claim.getClaimantId());
		if (claim.getCurrentOfficerId() != null && !viewer.isClaimant()) {
			userIds.add(claim.getCurrentOfficerId());
		}

		Map<Long, User> usersById = userService.findAllByIds(userIds);
		return toDetail(claim, viewer, usersById);
	}

	public ClaimDetailResponse toDetail(Claim claim, CurrentUser viewer, Map<Long, User> usersById) {
		PersonSummaryResponse claimant = toPersonSummary(claim.getClaimantId(), usersById);
		PersonSummaryResponse currentOfficer = toOfficerSummary(claim.getCurrentOfficerId(), viewer, usersById);

		return new ClaimDetailResponse(
				claim.getId(),
				claim.getClaimReference(),
				claim.getClaimType(),
				claim.getMarket(),
				claim.getCurrency(),
				claim.getStatus(),
				claim.getIncidentDate(),
				claim.getIncidentDescription(),
				MoneyFormatter.format(claim.getEstimatedLoss()),
				MoneyFormatter.format(claim.getSettlementAmount()),
				claimant,
				currentOfficer,
				claim.getWithdrawalReason(),
				claim.getWithdrawnAt(),
				claim.getSettledAt(),
				null,
				AllowedActionsCalculator.compute(claim, viewer),
				claim.getCreatedAt(),
				claim.getUpdatedAt()
		);
	}

	public PageResponse<ClaimSummaryResponse> toSummaryPage(Page<Claim> page, CurrentUser viewer) {
		Objects.requireNonNull(page, "page must not be null");
		Objects.requireNonNull(viewer, "viewer must not be null");

		Map<Long, User> usersById;
		if (viewer.isClaimant() || page.isEmpty()) {
			usersById = Map.of();
		} else {
			Set<Long> userIds = new LinkedHashSet<>();
			for (Claim claim : page.getContent()) {
				userIds.add(claim.getClaimantId());
				if (claim.getCurrentOfficerId() != null) {
					userIds.add(claim.getCurrentOfficerId());
				}
			}
			usersById = userService.findAllByIds(userIds);
		}

		return PageResponse.from(page, claim -> toSummary(claim, viewer, usersById));
	}

	public ClaimSummaryResponse toSummary(Claim claim, CurrentUser viewer, Map<Long, User> usersById) {
		String claimantName = null;
		String currentOfficerName = null;
		if (!viewer.isClaimant()) {
			User claimant = usersById.get(claim.getClaimantId());
			claimantName = claimant != null ? claimant.getName() : "Unknown user";
			if (claim.getCurrentOfficerId() != null) {
				User officer = usersById.get(claim.getCurrentOfficerId());
				currentOfficerName = officer != null ? officer.getName() : "Unknown user";
			}
		}

		return new ClaimSummaryResponse(
				claim.getId(),
				claim.getClaimReference(),
				claim.getClaimType(),
				claim.getMarket(),
				claim.getCurrency(),
				claim.getStatus(),
				claim.getIncidentDate(),
				MoneyFormatter.format(claim.getEstimatedLoss()),
				MoneyFormatter.format(claim.getSettlementAmount()),
				claimantName,
				currentOfficerName,
				claim.getCreatedAt(),
				claim.getUpdatedAt()
		);
	}

	private PersonSummaryResponse toPersonSummary(Long userId, Map<Long, User> usersById) {
		User user = usersById.get(userId);
		String name = user != null ? user.getName() : "Unknown user";
		return new PersonSummaryResponse(userId, name);
	}

	private PersonSummaryResponse toOfficerSummary(Long officerId, CurrentUser viewer, Map<Long, User> usersById) {
		if (officerId == null) {
			return null;
		}
		if (viewer.isClaimant()) {
			return new PersonSummaryResponse(null, MASKED_OFFICER_NAME);
		}
		return toPersonSummary(officerId, usersById);
	}
}
