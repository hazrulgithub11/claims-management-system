package com.claimsplatform.claims.application;

import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.claims.api.dto.TimelineEventResponse;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import com.claimsplatform.users.application.UserService;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for building a claim's role-scoped, audit-backed timeline (feature-specs/audit-log.md §3–§8).
 */
@Service
@Transactional(readOnly = true)
public class ClaimTimelineService {

	private final ClaimService claimService;
	private final AuditService auditService;
	private final UserService userService;
	private final ClaimTimelineMapper timelineMapper;
	private final CurrentUserProvider currentUserProvider;

	public ClaimTimelineService(
			ClaimService claimService,
			AuditService auditService,
			UserService userService,
			ClaimTimelineMapper timelineMapper,
			CurrentUserProvider currentUserProvider
	) {
		this.claimService = claimService;
		this.auditService = auditService;
		this.userService = userService;
		this.timelineMapper = timelineMapper;
		this.currentUserProvider = currentUserProvider;
	}

	/**
	 * AUD-4 / AUD-5 / OQ-10: returns chronological CLAIM audit events for a readable claim, filtered and masked for claimants.
	 */
	public List<TimelineEventResponse> getTimeline(Long claimId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();
		Claim claim = claimService.requireReadableClaim(claimId, currentUser);

		List<AuditLog> auditEntries = auditService.findForClaim(claim.getId());
		if (auditEntries.isEmpty()) {
			return List.of();
		}

		Set<Long> userIdsToLoad = collectVisibleUserIds(auditEntries, currentUser);
		Map<Long, User> usersById = userService.findAllByIds(userIdsToLoad);

		List<TimelineEventResponse> timeline = new ArrayList<>(auditEntries.size());
		for (AuditLog entry : auditEntries) {
			TimelineEventResponse mapped = timelineMapper.toEvent(entry, claim.getCurrency(), currentUser, usersById);
			if (mapped != null) {
				timeline.add(mapped);
			}
		}
		return List.copyOf(timeline);
	}

	private Set<Long> collectVisibleUserIds(List<AuditLog> entries, CurrentUser viewer) {
		Set<Long> userIds = new LinkedHashSet<>();
		for (AuditLog entry : entries) {
			if (viewer.isClaimant()) {
				// Never even load staff user records when building a claimant's masked timeline.
				if (entry.getActorId() != null && UserRole.CLAIMANT.name().equals(entry.getActorRole())) {
					userIds.add(entry.getActorId());
				}
			} else {
				if (entry.getActorId() != null) {
					userIds.add(entry.getActorId());
				}
				Long toOfficerId = ClaimTimelineMapper.longDetail(entry.getDetails(), "toOfficerId");
				if (toOfficerId != null) {
					userIds.add(toOfficerId);
				}
			}
		}
		return userIds;
	}
}
