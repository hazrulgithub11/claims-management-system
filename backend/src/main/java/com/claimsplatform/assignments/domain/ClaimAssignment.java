package com.claimsplatform.assignments.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "claim_assignments")
public class ClaimAssignment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "claim_id", nullable = false, updatable = false)
	private Long claimId;

	@Column(name = "officer_id", nullable = false, updatable = false)
	private Long officerId;

	@Column(name = "assigned_by", nullable = false, updatable = false)
	private Long assignedBy;

	@Column(name = "assigned_at", nullable = false, updatable = false)
	private Instant assignedAt;

	@Column(name = "released_at")
	private Instant releasedAt;

	@Column(name = "release_reason", columnDefinition = "text")
	private String releaseReason;

	@Enumerated(EnumType.STRING)
	@Column(name = "assignment_status", nullable = false, length = 20)
	private AssignmentStatus assignmentStatus;

	protected ClaimAssignment() {
	}

	public ClaimAssignment(Long claimId, Long officerId, Long assignedBy, Instant assignedAt) {
		this.claimId = Objects.requireNonNull(claimId, "claimId must not be null");
		this.officerId = Objects.requireNonNull(officerId, "officerId must not be null");
		this.assignedBy = Objects.requireNonNull(assignedBy, "assignedBy must not be null");
		this.assignedAt = Objects.requireNonNull(assignedAt, "assignedAt must not be null");
		this.assignmentStatus = AssignmentStatus.ACTIVE;
	}

	public void markReleased(String reason, Instant releasedAt) {
		this.releaseReason = Objects.requireNonNull(reason, "reason must not be null");
		this.releasedAt = Objects.requireNonNull(releasedAt, "releasedAt must not be null");
		this.assignmentStatus = AssignmentStatus.RELEASED;
	}

	public void markReassigned(String reason, Instant releasedAt) {
		this.releaseReason = Objects.requireNonNull(reason, "reason must not be null");
		this.releasedAt = Objects.requireNonNull(releasedAt, "releasedAt must not be null");
		this.assignmentStatus = AssignmentStatus.REASSIGNED;
	}

	public void markCompleted(Instant completedAt) {
		this.releasedAt = Objects.requireNonNull(completedAt, "completedAt must not be null");
		this.assignmentStatus = AssignmentStatus.COMPLETED;
	}

	public Long getId() {
		return id;
	}

	public Long getClaimId() {
		return claimId;
	}

	public Long getOfficerId() {
		return officerId;
	}

	public Long getAssignedBy() {
		return assignedBy;
	}

	public Instant getAssignedAt() {
		return assignedAt;
	}

	public Instant getReleasedAt() {
		return releasedAt;
	}

	public String getReleaseReason() {
		return releaseReason;
	}

	public AssignmentStatus getAssignmentStatus() {
		return assignmentStatus;
	}
}
