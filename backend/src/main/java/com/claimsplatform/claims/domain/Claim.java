package com.claimsplatform.claims.domain;

import com.claimsplatform.shared.error.InvalidStateTransitionException;
import com.claimsplatform.users.domain.UserRole;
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
import java.math.RoundingMode;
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

	public boolean isTerminal() {
		return status.isTerminal();
	}

	public ClaimStatus apply(ClaimTransition transition, Instant now) {
		Objects.requireNonNull(transition, "transition must not be null");
		Objects.requireNonNull(now, "now must not be null");
		this.status = transition.apply(this.status);
		this.updatedAt = now;
		return this.status;
	}

	public ClaimStatus apply(ClaimTransition transition, UserRole actorRole, Instant now) {
		Objects.requireNonNull(transition, "transition must not be null");
		Objects.requireNonNull(actorRole, "actorRole must not be null");
		Objects.requireNonNull(now, "now must not be null");
		this.status = transition.apply(this.status, actorRole);
		this.updatedAt = now;
		return this.status;
	}

	public void assignTo(Long officerId, Instant now) {
		Objects.requireNonNull(officerId, "officerId must not be null");
		Objects.requireNonNull(now, "now must not be null");
		this.status = ClaimTransition.PICK_UP.apply(this.status, UserRole.OFFICER);
		this.currentOfficerId = officerId;
		this.updatedAt = now;
	}

	public void reassignTo(Long newOfficerId, Instant now) {
		Objects.requireNonNull(newOfficerId, "newOfficerId must not be null");
		Objects.requireNonNull(now, "now must not be null");
		if (!this.status.allowsReassignment()) {
			throw new InvalidStateTransitionException("Cannot reassign claim in status " + this.status + ".");
		}
		this.currentOfficerId = newOfficerId;
		this.updatedAt = now;
	}

	public void release(Instant now) {
		Objects.requireNonNull(now, "now must not be null");
		this.status = ClaimTransition.RELEASE.apply(this.status, UserRole.OFFICER);
		this.currentOfficerId = null;
		this.updatedAt = now;
	}

	public void withdraw(String reason, Instant now) {
		Objects.requireNonNull(reason, "reason must not be null");
		Objects.requireNonNull(now, "now must not be null");
		String trimmedReason = reason.trim();
		if (trimmedReason.isEmpty()) {
			throw new IllegalArgumentException("Withdrawal reason must not be blank");
		}
		this.status = ClaimTransition.WITHDRAW.apply(this.status, UserRole.CLAIMANT);
		this.withdrawalReason = trimmedReason;
		this.withdrawnAt = now;
		this.updatedAt = now;
	}

	public void requestInformation(Instant now) {
		Objects.requireNonNull(now, "now must not be null");
		this.status = ClaimTransition.REQUEST_INFO.apply(this.status, UserRole.OFFICER);
		this.updatedAt = now;
	}

	public void provideInformation(Instant now) {
		Objects.requireNonNull(now, "now must not be null");
		this.status = ClaimTransition.PROVIDE_INFO.apply(this.status, UserRole.CLAIMANT);
		this.updatedAt = now;
	}

	public void approve(BigDecimal settlementAmount, UserRole actorRole, Instant now) {
		Objects.requireNonNull(settlementAmount, "settlementAmount must not be null");
		Objects.requireNonNull(actorRole, "actorRole must not be null");
		Objects.requireNonNull(now, "now must not be null");
		if (settlementAmount.compareTo(BigDecimal.ZERO) <= 0) {
			throw new IllegalArgumentException("Settlement amount must be greater than zero");
		}
		this.status = ClaimTransition.APPROVE.apply(this.status, actorRole);
		this.settlementAmount = settlementAmount.setScale(2, RoundingMode.HALF_UP);
		this.updatedAt = now;
	}

	public void reject(UserRole actorRole, Instant now) {
		Objects.requireNonNull(actorRole, "actorRole must not be null");
		Objects.requireNonNull(now, "now must not be null");
		this.status = ClaimTransition.REJECT.apply(this.status, actorRole);
		this.updatedAt = now;
	}

	public void settle(Long settledByOfficerId, Instant now) {
		Objects.requireNonNull(settledByOfficerId, "settledByOfficerId must not be null");
		Objects.requireNonNull(now, "now must not be null");
		this.status = ClaimTransition.SETTLE.apply(this.status, UserRole.OFFICER);
		this.settledBy = settledByOfficerId;
		this.settledAt = now;
		this.updatedAt = now;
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
