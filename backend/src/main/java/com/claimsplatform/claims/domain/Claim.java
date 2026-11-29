package com.claimsplatform.claims.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "claims")
public class Claim {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "claim_reference", nullable = false, unique = true, length = 32)
	private String claimReference;

	@Column(name = "claimant_id", nullable = false, updatable = false)
	private Long claimantId;

	@Enumerated(EnumType.STRING)
	@Column(name = "claim_type", nullable = false, length = 20)
	private ClaimType claimType;

	@Column(name = "market", nullable = false, length = 20)
	private String market;

	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(name = "currency", nullable = false, length = 3, columnDefinition = "char(3)")
	private String currency;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private ClaimStatus status;

	@Column(name = "incident_date", nullable = false)
	private LocalDate incidentDate;

	@Column(name = "incident_description", nullable = false, columnDefinition = "text")
	private String incidentDescription;

	@Column(name = "estimated_loss", nullable = false, precision = 14, scale = 2)
	private BigDecimal estimatedLoss;

	@Column(name = "settlement_amount", precision = 14, scale = 2)
	private BigDecimal settlementAmount;

	@Column(name = "current_officer_id")
	private Long currentOfficerId;

	@Column(name = "withdrawal_reason", columnDefinition = "text")
	private String withdrawalReason;

	@Column(name = "withdrawn_at")
	private Instant withdrawnAt;

	@Column(name = "settled_at")
	private Instant settledAt;

	@Column(name = "settled_by")
	private Long settledBy;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected Claim() {
	}

	public Claim(
			String claimReference,
			Long claimantId,
			ClaimType claimType,
			String market,
			String currency,
			LocalDate incidentDate,
			String incidentDescription,
			BigDecimal estimatedLoss,
			Instant createdAt
	) {
		this.claimReference = Objects.requireNonNull(claimReference, "claimReference must not be null");
		this.claimantId = Objects.requireNonNull(claimantId, "claimantId must not be null");
		this.claimType = Objects.requireNonNull(claimType, "claimType must not be null");
		this.market = Objects.requireNonNull(market, "market must not be null");
		this.currency = Objects.requireNonNull(currency, "currency must not be null");
		this.status = ClaimStatus.PENDING_ASSIGNMENT;
		this.incidentDate = Objects.requireNonNull(incidentDate, "incidentDate must not be null");
		this.incidentDescription = Objects.requireNonNull(incidentDescription, "incidentDescription must not be null");
		this.estimatedLoss = Objects.requireNonNull(estimatedLoss, "estimatedLoss must not be null");
		this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
		this.updatedAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public String getClaimReference() {
		return claimReference;
	}

	public Long getClaimantId() {
		return claimantId;
	}

	public ClaimType getClaimType() {
		return claimType;
	}

	public String getMarket() {
		return market;
	}

	public String getCurrency() {
		return currency;
	}

	public ClaimStatus getStatus() {
		return status;
	}

	public LocalDate getIncidentDate() {
		return incidentDate;
	}

	public String getIncidentDescription() {
		return incidentDescription;
	}

	public BigDecimal getEstimatedLoss() {
		return estimatedLoss;
	}

	public BigDecimal getSettlementAmount() {
		return settlementAmount;
	}

	public Long getCurrentOfficerId() {
		return currentOfficerId;
	}

	public String getWithdrawalReason() {
		return withdrawalReason;
	}

	public Instant getWithdrawnAt() {
		return withdrawnAt;
	}

	public Instant getSettledAt() {
		return settledAt;
	}

	public Long getSettledBy() {
		return settledBy;
	}

	public long getVersion() {
		return version;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
