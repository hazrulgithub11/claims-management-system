package com.claimsplatform.management.infrastructure;

import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
	 * Computes per-currency liability exposure totals according to reporting-and-liability-exposure.md §3 (OQ-06, OQ-14).
	 */
	public List<LiabilityTotalsRow> findLiabilityTotals() {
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
				GROUP BY TRIM(currency)
				ORDER BY TRIM(currency) ASC
				""";
		return jdbcTemplate.query(sql, ManagementQueryRepository::mapLiabilityTotalsRow);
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
}
