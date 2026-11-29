package com.claimsplatform.management.infrastructure;

import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.management.domain.LiabilityGroupBy;
import com.claimsplatform.users.domain.UserRole;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Read-only aggregate SQL queries for the {@code management} reporting module (architecture.md §3.2 rule 5).
 */
@Repository
public class ManagementQueryRepository {

	private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

	private final NamedParameterJdbcTemplate jdbcTemplate;

	public ManagementQueryRepository(NamedParameterJdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	/**
	 * Counts claims grouped by status across all rows in {@code claims}.
	 */
	public Map<ClaimStatus, Long> countClaimsByStatus() {
		String sql = """
				SELECT status, COUNT(*) AS claim_count
				FROM claims
				GROUP BY status
				""";
		Map<ClaimStatus, Long> counts = new EnumMap<>(ClaimStatus.class);
		jdbcTemplate.query(sql, rs -> {
			ClaimStatus status = ClaimStatus.valueOf(rs.getString("status"));
			counts.put(status, rs.getLong("claim_count"));
		});
		return counts;
	}

	/**
	 * Counts claims grouped by claim type across all rows in {@code claims}.
	 */
	public Map<ClaimType, Long> countClaimsByType() {
		String sql = """
				SELECT claim_type, COUNT(*) AS claim_count
				FROM claims
				GROUP BY claim_type
				""";
		Map<ClaimType, Long> counts = new EnumMap<>(ClaimType.class);
		jdbcTemplate.query(sql, rs -> {
			ClaimType type = ClaimType.valueOf(rs.getString("claim_type"));
			counts.put(type, rs.getLong("claim_count"));
		});
		return counts;
	}

	/**
	 * Returns the submission timestamp of the oldest claim still in {@code PENDING_ASSIGNMENT}, if any.
	 */
	public Optional<Instant> findOldestPendingSubmittedAt() {
		String sql = """
				SELECT MIN(created_at) AS oldest_pending_submitted_at
				FROM claims
				WHERE status = 'PENDING_ASSIGNMENT'
				""";
		Instant oldest = jdbcTemplate.query(sql, rs -> {
			if (!rs.next()) {
				return null;
			}
			OffsetDateTime timestamp = rs.getObject("oldest_pending_submitted_at", OffsetDateTime.class);
			return timestamp != null ? timestamp.toInstant() : null;
		});
		return Optional.ofNullable(oldest);
	}

	/**
	 * Counts claims currently in {@code PENDING_ASSIGNMENT}.
	 */
	public long countPendingAssignmentClaims() {
		String sql = """
				SELECT COUNT(*)
				FROM claims
				WHERE status = 'PENDING_ASSIGNMENT'
				""";
		Long count = jdbcTemplate.getJdbcTemplate().queryForObject(sql, Long.class);
		return count != null ? count : 0L;
	}

	/**
	 * Returns active workload breakdown for every active officer, including those with zero assigned claims.
	 */
	public List<OfficerWorkloadRow> findActiveOfficerWorkloads() {
		String sql = """
				SELECT
					u.id AS officer_id,
					u.name AS officer_name,
					COUNT(c.id) FILTER (WHERE c.status = 'UNDER_REVIEW') AS under_review,
					COUNT(c.id) FILTER (WHERE c.status = 'INFORMATION_REQUESTED') AS information_requested,
					COUNT(c.id) FILTER (WHERE c.status = 'APPROVED') AS approved_awaiting_settlement
				FROM users u
				LEFT JOIN claims c
					ON c.current_officer_id = u.id
					AND c.status IN ('UNDER_REVIEW', 'INFORMATION_REQUESTED', 'APPROVED')
				WHERE u.role = 'OFFICER'
				  AND u.active = TRUE
				GROUP BY u.id, u.name
				ORDER BY u.name ASC, u.id ASC
				""";
		return jdbcTemplate.query(sql, (rs, rowNum) -> new OfficerWorkloadRow(
				rs.getLong("officer_id"),
				rs.getString("officer_name"),
				rs.getLong("under_review"),
				rs.getLong("information_requested"),
				rs.getLong("approved_awaiting_settlement")
		));
	}

	/**
	 * Computes unfiltered per-currency liability exposure totals (shared by dashboard and liability-exposure).
	 */
	public List<LiabilityTotalsRow> findLiabilityTotals() {
		return findLiabilityTotals(null, null);
	}

	/**
	 * Computes per-currency liability exposure totals according to reporting-and-liability-exposure.md §3 (OQ-06, OQ-14),
	 * optionally filtered by {@code market} and/or {@code claimType}.
	 */
	public List<LiabilityTotalsRow> findLiabilityTotals(String market, ClaimType claimType) {
		MapSqlParameterSource params = new MapSqlParameterSource();
		String whereClause = buildClaimFilterWhere(market, claimType, params);

		String sql = """
				SELECT
					TRIM(currency) AS currency,
					COALESCE(SUM(estimated_loss) FILTER (
						WHERE status IN ('PENDING_ASSIGNMENT', 'UNDER_REVIEW', 'INFORMATION_REQUESTED')
					), 0.00) AS open_estimated_exposure,
					COALESCE(SUM(settlement_amount) FILTER (WHERE status = 'APPROVED'), 0.00) AS approved_not_settled,
					COALESCE(SUM(settlement_amount) FILTER (WHERE status IN ('APPROVED', 'SETTLED')), 0.00) AS total_approved_settlement,
					COALESCE(SUM(settlement_amount) FILTER (WHERE status = 'SETTLED'), 0.00) AS total_settled,
					COUNT(*) FILTER (
						WHERE status IN ('PENDING_ASSIGNMENT', 'UNDER_REVIEW', 'INFORMATION_REQUESTED')
					) AS open_claim_count,
					COUNT(*) FILTER (WHERE status = 'APPROVED') AS approved_not_settled_count
				FROM claims
				%s
				GROUP BY TRIM(currency)
				ORDER BY TRIM(currency) ASC
				""".formatted(whereClause);
		return jdbcTemplate.query(sql, params, ManagementQueryRepository::mapLiabilityTotalsRow);
	}

	/**
	 * Computes grouped (by {@code market} or {@code claimType}) per-currency liability exposure rows.
	 */
	public List<LiabilityBreakdownRow> findLiabilityBreakdown(
			LiabilityGroupBy groupBy,
			String market,
			ClaimType claimType
	) {
		if (groupBy == null || groupBy == LiabilityGroupBy.NONE) {
			return List.of();
		}
		String groupColumn = switch (groupBy) {
			case MARKET -> "market";
			case CLAIM_TYPE -> "claim_type";
			case NONE -> throw new IllegalStateException("NONE groupBy should return early");
		};

		MapSqlParameterSource params = new MapSqlParameterSource();
		String whereClause = buildClaimFilterWhere(market, claimType, params);

		String sql = """
				SELECT
					%s AS group_key,
					TRIM(currency) AS currency,
					COALESCE(SUM(estimated_loss) FILTER (
						WHERE status IN ('PENDING_ASSIGNMENT', 'UNDER_REVIEW', 'INFORMATION_REQUESTED')
					), 0.00) AS open_estimated_exposure,
					COALESCE(SUM(settlement_amount) FILTER (WHERE status = 'APPROVED'), 0.00) AS approved_not_settled,
					COALESCE(SUM(settlement_amount) FILTER (WHERE status IN ('APPROVED', 'SETTLED')), 0.00) AS total_approved_settlement,
					COALESCE(SUM(settlement_amount) FILTER (WHERE status = 'SETTLED'), 0.00) AS total_settled
				FROM claims
				%s
				GROUP BY %s, TRIM(currency)
				ORDER BY group_key ASC, TRIM(currency) ASC
				""".formatted(groupColumn, whereClause, groupColumn);
		return jdbcTemplate.query(sql, params, ManagementQueryRepository::mapLiabilityBreakdownRow);
	}

	/**
	 * Aggregates per-person decision, settlement, release, and exact elapsed-second metrics over an optional UTC window.
	 */
	public List<PersonPerformanceRow> findPerformanceMetrics(Instant fromInclusive, Instant toExclusive) {
		MapSqlParameterSource params = new MapSqlParameterSource();
		StringBuilder decisionWhere = new StringBuilder("WHERE 1 = 1");
		StringBuilder settlementWhere = new StringBuilder("WHERE c.settled_by IS NOT NULL AND c.settled_at IS NOT NULL");
		StringBuilder releaseWhere = new StringBuilder(
				"WHERE a.assignment_status = 'RELEASED' AND a.released_at IS NOT NULL"
		);

		if (fromInclusive != null) {
			OffsetDateTime fromOdt = OffsetDateTime.ofInstant(fromInclusive, ZoneOffset.UTC);
			params.addValue("fromInclusive", fromOdt);
			decisionWhere.append(" AND d.decided_at >= :fromInclusive");
			settlementWhere.append(" AND c.settled_at >= :fromInclusive");
			releaseWhere.append(" AND a.released_at >= :fromInclusive");
		}
		if (toExclusive != null) {
			OffsetDateTime toOdt = OffsetDateTime.ofInstant(toExclusive, ZoneOffset.UTC);
			params.addValue("toExclusive", toOdt);
			decisionWhere.append(" AND d.decided_at < :toExclusive");
			settlementWhere.append(" AND c.settled_at < :toExclusive");
			releaseWhere.append(" AND a.released_at < :toExclusive");
		}

		String sql = """
				WITH first_assignments AS (
					SELECT claim_id, MIN(assigned_at) AS first_assigned_at
					FROM claim_assignments
					GROUP BY claim_id
				),
				decision_stats AS (
					SELECT
						d.decided_by AS user_id,
						COUNT(*) AS processed,
						COUNT(*) FILTER (WHERE d.decision = 'APPROVED') AS approvals,
						COUNT(*) FILTER (WHERE d.decision = 'REJECTED') AS rejections,
						SUM(EXTRACT(EPOCH FROM (d.decided_at - fa.first_assigned_at)))
							FILTER (WHERE fa.first_assigned_at IS NOT NULL) AS total_handling_seconds,
						COUNT(fa.first_assigned_at) AS handling_count,
						SUM(EXTRACT(EPOCH FROM (d.decided_at - c.created_at))) AS total_time_to_decision_seconds,
						COUNT(d.id) AS time_to_decision_count
					FROM claim_decisions d
					JOIN claims c ON c.id = d.claim_id
					LEFT JOIN first_assignments fa ON fa.claim_id = d.claim_id
					%s
					GROUP BY d.decided_by
				),
				settlement_stats AS (
					SELECT
						c.settled_by AS user_id,
						COUNT(*) AS settled
					FROM claims c
					%s
					GROUP BY c.settled_by
				),
				release_stats AS (
					SELECT
						a.officer_id AS user_id,
						COUNT(*) AS releases
					FROM claim_assignments a
					%s
					GROUP BY a.officer_id
				)
				SELECT
					u.id AS user_id,
					u.name AS name,
					u.role AS role,
					COALESCE(ds.processed, 0) AS processed,
					COALESCE(ds.approvals, 0) AS approvals,
					COALESCE(ds.rejections, 0) AS rejections,
					COALESCE(ss.settled, 0) AS settled,
					COALESCE(rs.releases, 0) AS releases,
					ds.total_handling_seconds,
					COALESCE(ds.handling_count, 0) AS handling_count,
					ds.total_time_to_decision_seconds,
					COALESCE(ds.time_to_decision_count, 0) AS time_to_decision_count
				FROM users u
				LEFT JOIN decision_stats ds ON ds.user_id = u.id
				LEFT JOIN settlement_stats ss ON ss.user_id = u.id
				LEFT JOIN release_stats rs ON rs.user_id = u.id
				WHERE (u.role IN ('OFFICER', 'MANAGER') AND u.active = TRUE)
				   OR ds.user_id IS NOT NULL
				   OR ss.user_id IS NOT NULL
				   OR rs.user_id IS NOT NULL
				ORDER BY
					CASE u.role WHEN 'OFFICER' THEN 0 WHEN 'MANAGER' THEN 1 ELSE 2 END,
					u.name ASC,
					u.id ASC
				""".formatted(decisionWhere, settlementWhere, releaseWhere);

		return jdbcTemplate.query(sql, params, ManagementQueryRepository::mapPersonPerformanceRow);
	}

	private static String buildClaimFilterWhere(String market, ClaimType claimType, MapSqlParameterSource params) {
		List<String> predicates = new ArrayList<>();
		if (market != null && !market.isBlank()) {
			predicates.add("market = :market");
			params.addValue("market", market.trim());
		}
		if (claimType != null) {
			predicates.add("claim_type = :claimType");
			params.addValue("claimType", claimType.name());
		}
		if (predicates.isEmpty()) {
			return "";
		}
		return "WHERE " + String.join(" AND ", predicates) + "\n";
	}

	private static LiabilityTotalsRow mapLiabilityTotalsRow(ResultSet rs, int rowNum) throws SQLException {
		return new LiabilityTotalsRow(
				rs.getString("currency"),
				moneyOrZero(rs.getBigDecimal("open_estimated_exposure")),
				moneyOrZero(rs.getBigDecimal("approved_not_settled")),
				moneyOrZero(rs.getBigDecimal("total_approved_settlement")),
				moneyOrZero(rs.getBigDecimal("total_settled")),
				rs.getLong("open_claim_count"),
				rs.getLong("approved_not_settled_count")
		);
	}

	private static LiabilityBreakdownRow mapLiabilityBreakdownRow(ResultSet rs, int rowNum) throws SQLException {
		return new LiabilityBreakdownRow(
				rs.getString("group_key"),
				rs.getString("currency"),
				moneyOrZero(rs.getBigDecimal("open_estimated_exposure")),
				moneyOrZero(rs.getBigDecimal("approved_not_settled")),
				moneyOrZero(rs.getBigDecimal("total_approved_settlement")),
				moneyOrZero(rs.getBigDecimal("total_settled"))
		);
	}

	private static PersonPerformanceRow mapPersonPerformanceRow(ResultSet rs, int rowNum) throws SQLException {
		return new PersonPerformanceRow(
				rs.getLong("user_id"),
				rs.getString("name"),
				UserRole.valueOf(rs.getString("role")),
				rs.getLong("processed"),
				rs.getLong("approvals"),
				rs.getLong("rejections"),
				rs.getLong("settled"),
				rs.getLong("releases"),
				rs.getBigDecimal("total_handling_seconds"),
				rs.getLong("handling_count"),
				rs.getBigDecimal("total_time_to_decision_seconds"),
				rs.getLong("time_to_decision_count")
		);
	}

	static BigDecimal moneyOrZero(BigDecimal value) {
		if (value == null) {
			return ZERO_MONEY;
		}
		return value.setScale(2, RoundingMode.HALF_UP);
	}

	public record OfficerWorkloadRow(
			Long officerId,
			String officerName,
			long underReview,
			long informationRequested,
			long approvedAwaitingSettlement
	) {
		public long totalActive() {
			return underReview + informationRequested + approvedAwaitingSettlement;
		}
	}

	public record LiabilityTotalsRow(
			String currency,
			BigDecimal openEstimatedExposure,
			BigDecimal approvedNotSettled,
			BigDecimal totalApprovedSettlement,
			BigDecimal totalSettled,
			long openClaimCount,
			long approvedNotSettledCount
	) {
		public BigDecimal outstandingExposure() {
			return openEstimatedExposure.add(approvedNotSettled);
		}
	}

	public record LiabilityBreakdownRow(
			String group,
			String currency,
			BigDecimal openEstimatedExposure,
			BigDecimal approvedNotSettled,
			BigDecimal totalApprovedSettlement,
			BigDecimal totalSettled
	) {
		public BigDecimal outstandingExposure() {
			return openEstimatedExposure.add(approvedNotSettled);
		}
	}

	public record PersonPerformanceRow(
			Long userId,
			String name,
			UserRole role,
			long processed,
			long approvals,
			long rejections,
			long settled,
			long releases,
			BigDecimal totalHandlingSeconds,
			long handlingCount,
			BigDecimal totalTimeToDecisionSeconds,
			long timeToDecisionCount
	) {
	}
}
