package com.claimsplatform.management.application;

import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.management.api.dto.LiabilitySummaryItemResponse;
import com.claimsplatform.management.api.dto.ManagementDashboardResponse;
import com.claimsplatform.management.api.dto.OfficerWorkloadResponse;
import com.claimsplatform.management.api.dto.TeamWorkloadResponse;
import com.claimsplatform.management.infrastructure.ManagementQueryRepository;
import com.claimsplatform.management.infrastructure.ManagementQueryRepository.LiabilityTotalsRow;
import com.claimsplatform.management.infrastructure.ManagementQueryRepository.OfficerWorkloadRow;
import com.claimsplatform.shared.api.MoneyFormatter;
import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only application service for management dashboard, team workload, performance, and liability exposure reports.
 */
@Service
@Transactional(readOnly = true)
public class ManagementService {

	private final ManagementQueryRepository queryRepository;
	private final Clock clock;

	public ManagementService(ManagementQueryRepository queryRepository, Clock clock) {
		this.queryRepository = queryRepository;
		this.clock = clock;
	}

	/**
	 * DSH-1 / DSH-3 / DSH-5 / DSH-7: builds the real-time manager dashboard summary directly from database aggregates.
	 */
	@PreAuthorize("hasRole('MANAGER')")
	public ManagementDashboardResponse getDashboard() {
		Instant generatedAt = Instant.now(clock);

		Map<ClaimStatus, Long> rawStatusCounts = queryRepository.countClaimsByStatus();
		Map<ClaimStatus, Long> countsByStatus = new LinkedHashMap<>();
		for (ClaimStatus status : ClaimStatus.values()) {
			countsByStatus.put(status, rawStatusCounts.getOrDefault(status, 0L));
		}

		long openClaims = countsByStatus.get(ClaimStatus.PENDING_ASSIGNMENT)
				+ countsByStatus.get(ClaimStatus.UNDER_REVIEW)
				+ countsByStatus.get(ClaimStatus.INFORMATION_REQUESTED)
				+ countsByStatus.get(ClaimStatus.APPROVED);

		Instant oldestPendingSubmittedAt = queryRepository.findOldestPendingSubmittedAt().orElse(null);

		Map<ClaimType, Long> rawTypeCounts = queryRepository.countClaimsByType();
		Map<ClaimType, Long> countsByType = new LinkedHashMap<>();
		for (ClaimType type : ClaimType.values()) {
			countsByType.put(type, rawTypeCounts.getOrDefault(type, 0L));
		}

		List<LiabilitySummaryItemResponse> liabilitySummary = queryRepository.findLiabilityTotals().stream()
				.map(ManagementService::toLiabilitySummaryItem)
				.toList();

		return new ManagementDashboardResponse(
				generatedAt,
				Collections.unmodifiableMap(countsByStatus),
				openClaims,
				oldestPendingSubmittedAt,
				Collections.unmodifiableMap(countsByType),
				liabilitySummary
		);
	}

	/**
	 * DSH-2 / DSH-4 / OQ-04 / OQ-09: returns pending queue count and active workload per active officer.
	 */
	@PreAuthorize("hasAnyRole('MANAGER', 'OFFICER')")
	public TeamWorkloadResponse getWorkload() {
		Instant generatedAt = Instant.now(clock);
		long pendingAssignment = queryRepository.countPendingAssignmentClaims();
		List<OfficerWorkloadResponse> officers = queryRepository.findActiveOfficerWorkloads().stream()
				.map(ManagementService::toOfficerWorkloadResponse)
				.toList();

		return new TeamWorkloadResponse(generatedAt, pendingAssignment, officers);
	}

	private static LiabilitySummaryItemResponse toLiabilitySummaryItem(LiabilityTotalsRow row) {
		return new LiabilitySummaryItemResponse(
				row.currency(),
				MoneyFormatter.format(row.outstandingExposure())
		);
	}

	private static OfficerWorkloadResponse toOfficerWorkloadResponse(OfficerWorkloadRow row) {
		return new OfficerWorkloadResponse(
				row.officerId(),
				row.officerName(),
				row.underReview(),
				row.informationRequested(),
				row.approvedAwaitingSettlement(),
				row.totalActive()
		);
	}
}
