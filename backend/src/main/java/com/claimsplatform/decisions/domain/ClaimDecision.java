package com.claimsplatform.decisions.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "claim_decisions")
public class ClaimDecision {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "claim_id", nullable = false, updatable = false)
	private Long claimId;

	@Enumerated(EnumType.STRING)
	@Column(name = "decision", nullable = false, length = 20, updatable = false)
	private DecisionType decision;

	@Column(name = "decision_reason", columnDefinition = "text", updatable = false)
	private String decisionReason;

	@Column(name = "settlement_amount", precision = 14, scale = 2, updatable = false)
	private BigDecimal settlementAmount;

	@Column(name = "decided_by", nullable = false, updatable = false)
	private Long decidedBy;

	@Enumerated(EnumType.STRING)
	@Column(name = "decided_by_role", nullable = false, length = 20, updatable = false)
	private DecisionMakerRole decidedByRole;

	@Column(name = "decided_at", nullable = false, updatable = false)
	private Instant decidedAt;

	protected ClaimDecision() {
	}

	private ClaimDecision(
			Long claimId,
			DecisionType decision,
			String decisionReason,
			BigDecimal settlementAmount,
			Long decidedBy,
			DecisionMakerRole decidedByRole,
			Instant decidedAt
	) {
		this.claimId = Objects.requireNonNull(claimId, "claimId must not be null");
		this.decision = Objects.requireNonNull(decision, "decision must not be null");
		this.decisionReason = decisionReason;
		this.settlementAmount = settlementAmount;
		this.decidedBy = Objects.requireNonNull(decidedBy, "decidedBy must not be null");
		this.decidedByRole = Objects.requireNonNull(decidedByRole, "decidedByRole must not be null");
		this.decidedAt = Objects.requireNonNull(decidedAt, "decidedAt must not be null");
	}

	public static ClaimDecision approved(
			Long claimId,
			BigDecimal settlementAmount,
			String note,
			Long decidedBy,
			DecisionMakerRole decidedByRole,
			Instant decidedAt
	) {
		Objects.requireNonNull(settlementAmount, "settlementAmount must not be null for APPROVED decision");
		return new ClaimDecision(claimId, DecisionType.APPROVED, note, settlementAmount, decidedBy, decidedByRole, decidedAt);
	}

	public static ClaimDecision rejected(
			Long claimId,
			String reason,
			Long decidedBy,
			DecisionMakerRole decidedByRole,
			Instant decidedAt
	) {
		Objects.requireNonNull(reason, "reason must not be null for REJECTED decision");
		return new ClaimDecision(claimId, DecisionType.REJECTED, reason, null, decidedBy, decidedByRole, decidedAt);
	}

	public Long getId() {
		return id;
	}

	public Long getClaimId() {
		return claimId;
	}

	public DecisionType getDecision() {
		return decision;
	}

	public String getDecisionReason() {
		return decisionReason;
	}

	public BigDecimal getSettlementAmount() {
		return settlementAmount;
	}

	public Long getDecidedBy() {
		return decidedBy;
	}

	public DecisionMakerRole getDecidedByRole() {
		return decidedByRole;
	}

	public Instant getDecidedAt() {
		return decidedAt;
	}
}
