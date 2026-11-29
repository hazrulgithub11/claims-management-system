package com.claimsplatform.assignments.application;

import com.claimsplatform.claims.api.dto.ClaimSummaryResponse;
import com.claimsplatform.claims.application.ClaimService;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.shared.api.PageResponse;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for the shared assignment queue and claim assignment lifecycle.
 */
@Service
public class AssignmentService {

	private final ClaimService claimService;
	private final CurrentUserProvider currentUserProvider;

	public AssignmentService(ClaimService claimService, CurrentUserProvider currentUserProvider) {
		this.claimService = claimService;
		this.currentUserProvider = currentUserProvider;
	}

	/**
	 * ASG-2 / ASG-9: returns the shared queue of PENDING_ASSIGNMENT claims ordered oldest first for officers and managers.
	 */
	@PreAuthorize("hasAnyRole('OFFICER', 'MANAGER')")
	@Transactional(readOnly = true)
	public PageResponse<ClaimSummaryResponse> getSharedQueue(int page, int size, ClaimType type, String market) {
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();
		return claimService.listPendingQueue(page, size, type, market, currentUser);
	}
}
