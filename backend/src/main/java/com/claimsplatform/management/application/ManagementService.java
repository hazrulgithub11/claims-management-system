package com.claimsplatform.management.application;

import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.management.api.dto.LiabilityBreakdownRowResponse;
import com.claimsplatform.management.api.dto.LiabilityCurrencyTotalResponse;
import com.claimsplatform.management.api.dto.LiabilityExposureResponse;
import com.claimsplatform.management.api.dto.LiabilitySummaryItemResponse;
import com.claimsplatform.management.api.dto.ManagementDashboardResponse;
import com.claimsplatform.management.api.dto.OfficerWorkloadResponse;
import com.claimsplatform.management.api.dto.PersonPerformanceResponse;
import com.claimsplatform.management.api.dto.TeamPerformanceResponse;
import com.claimsplatform.management.api.dto.TeamPerformanceSummaryResponse;
import com.claimsplatform.management.api.dto.TeamWorkloadResponse;
import com.claimsplatform.management.domain.LiabilityGroupBy;
import com.claimsplatform.management.domain.PerformanceMetricsCalculator;
import com.claimsplatform.management.domain.PerformanceMetricsCalculator.DateRangeBounds;
import com.claimsplatform.management.infrastructure.ManagementQueryRepository;
import com.claimsplatform.management.infrastructure.ManagementQueryRepository.LiabilityBreakdownRow;
import com.claimsplatform.management.infrastructure.ManagementQueryRepository.LiabilityTotalsRow;
import com.claimsplatform.management.infrastructure.ManagementQueryRepository.OfficerWorkloadRow;
import com.claimsplatform.management.infrastructure.ManagementQueryRepository.PersonPerformanceRow;
import com.claimsplatform.shared.api.MoneyFormatter;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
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

	/**
	 * REP-2 / REP-4 / REP-6 / OQ-06 / OQ-14: computes real-time per-currency liability exposure and optional breakdown.
	 */
	@PreAuthorize("hasRole('MANAGER')")
	public LiabilityExposureResponse getLiabilityExposure(
			LiabilityGroupBy groupBy,
			String market,
			ClaimType claimType
	) {
		LiabilityGroupBy effectiveGroupBy = groupBy != null ? groupBy : LiabilityGroupBy.NONE;
		Instant generatedAt = Instant.now(clock);

		List<LiabilityCurrencyTotalResponse> totals = queryRepository.findLiabilityTotals(market, claimType).stream()
				.map(ManagementService::toLiabilityCurrencyTotal)
				.toList();

		List<LiabilityBreakdownRowResponse> breakdown = effectiveGroupBy == LiabilityGroupBy.NONE
				? List.of()
				: queryRepository.findLiabilityBreakdown(effectiveGroupBy, market, claimType).stream()
						.map(ManagementService::toLiabilityBreakdownRow)
						.toList();

		return new LiabilityExposureResponse(generatedAt, totals, breakdown);
	}

	/**
	 * REP-1 / REP-3 / REP-5 / OQ-04 / OQ-13: computes per-person and team performance metrics over an optional date range.
	 */
	@PreAuthorize("hasAnyRole('MANAGER', 'OFFICER')")
	public TeamPerformanceResponse getPerformance(LocalDate from, LocalDate to) {
		DateRangeBounds bounds = PerformanceMetricsCalculator.toUtcBounds(from, to);
		Instant generatedAt = Instant.now(clock);

		List<PersonPerformanceRow> rows = queryRepository.findPerformanceMetrics(
				bounds.fromInclusive(),
				bounds.toExclusive()
		);

		long teamProcessed = 0L;
		long teamApprovals = 0L;
		long teamRejections = 0L;
		long teamSettled = 0L;
		BigDecimal teamHandlingSeconds = BigDecimal.ZERO;
		long teamHandlingCount = 0L;
		BigDecimal teamTimeToDecisionSeconds = BigDecimal.ZERO;
		long teamTimeToDecisionCount = 0L;

		List<PersonPerformanceResponse> people = new ArrayList<>(rows.size());
		for (PersonPerformanceRow row : rows) {
			teamProcessed += row.processed();
			teamApprovals += row.approvals();
			teamRejections += row.rejections();
			teamSettled += row.settled();
			if (row.totalHandlingSeconds() != null && row.handlingCount() > 0) {
				teamHandlingSeconds = teamHandlingSeconds.add(row.totalHandlingSeconds());
				teamHandlingCount += row.handlingCount();
			}
			if (row.totalTimeToDecisionSeconds() != null && row.timeToDecisionCount() > 0) {
				teamTimeToDecisionSeconds = teamTimeToDecisionSeconds.add(row.totalTimeToDecisionSeconds());
				teamTimeToDecisionCount += row.timeToDecisionCount();
			}

			people.add(new PersonPerformanceResponse(
					row.userId(),
					row.name(),
					row.role(),
					row.processed(),
					row.approvals(),
					row.rejections(),
					row.settled(),
					row.releases(),
					PerformanceMetricsCalculator.averageHoursFromSeconds(
							row.totalHandlingSeconds(),
							row.handlingCount()
					),
					PerformanceMetricsCalculator.averageHoursFromSeconds(
							row.totalTimeToDecisionSeconds(),
							row.timeToDecisionCount()
					)
			));
		}

		TeamPerformanceSummaryResponse team = new TeamPerformanceSummaryResponse(
				teamProcessed,
				teamApprovals,
				teamRejections,
				teamSettled,
				PerformanceMetricsCalculator.averageHoursFromSeconds(
						teamHandlingCount > 0 ? teamHandlingSeconds : null,
						teamHandlingCount
				),
				PerformanceMetricsCalculator.averageHoursFromSeconds(
						teamTimeToDecisionCount > 0 ? teamTimeToDecisionSeconds : null,
						teamTimeToDecisionCount
				)
		);

		return new TeamPerformanceResponse(generatedAt, from, to, List.copyOf(people), team);
	}

	private static LiabilitySummaryItemResponse toLiabilitySummaryItem(LiabilityTotalsRow row) {
		return new LiabilitySummaryItemResponse(
				row.currency(),
				MoneyFormatter.format(row.outstandingExposure())
		);
	}

	private static LiabilityCurrencyTotalResponse toLiabilityCurrencyTotal(LiabilityTotalsRow row) {
		return new LiabilityCurrencyTotalResponse(
				row.currency(),
				MoneyFormatter.format(row.openEstimatedExposure()),
				MoneyFormatter.format(row.approvedNotSettled()),
				MoneyFormatter.format(row.outstandingExposure()),
				MoneyFormatter.format(row.totalApprovedSettlement()),
				MoneyFormatter.format(row.totalSettled()),
				row.openClaimCount(),
				row.approvedNotSettledCount()
		);
	}

	private static LiabilityBreakdownRowResponse toLiabilityBreakdownRow(LiabilityBreakdownRow row) {
		return new LiabilityBreakdownRowResponse(
				row.group(),
				row.currency(),
				MoneyFormatter.format(row.openEstimatedExposure()),
				MoneyFormatter.format(row.approvedNotSettled()),
				MoneyFormatter.format(row.outstandingExposure()),
				MoneyFormatter.format(row.totalApprovedSettlement()),
				MoneyFormatter.format(row.totalSettled())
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
