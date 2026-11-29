package com.claimsplatform.claims.domain;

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
@Table(name = "claim_information_requests")
public class ClaimInformationRequest {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "claim_id", nullable = false, updatable = false)
	private Long claimId;

	@Column(name = "requested_by", nullable = false, updatable = false)
	private Long requestedBy;

	@Column(name = "request_message", nullable = false, columnDefinition = "text")
	private String requestMessage;

	@Column(name = "requested_at", nullable = false, updatable = false)
	private Instant requestedAt;

	@Column(name = "response_message", columnDefinition = "text")
	private String responseMessage;

	@Column(name = "responded_by")
	private Long respondedBy;

	@Column(name = "responded_at")
	private Instant respondedAt;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private InformationRequestStatus status;

	protected ClaimInformationRequest() {
	}

	public ClaimInformationRequest(Long claimId, Long requestedBy, String requestMessage, Instant requestedAt) {
		this.claimId = Objects.requireNonNull(claimId, "claimId must not be null");
		this.requestedBy = Objects.requireNonNull(requestedBy, "requestedBy must not be null");
		this.requestMessage = Objects.requireNonNull(requestMessage, "requestMessage must not be null");
		this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt must not be null");
		this.status = InformationRequestStatus.OPEN;
	}

	public void respond(Long respondedBy, String responseMessage, Instant respondedAt) {
		this.respondedBy = Objects.requireNonNull(respondedBy, "respondedBy must not be null");
		this.responseMessage = Objects.requireNonNull(responseMessage, "responseMessage must not be null");
		this.respondedAt = Objects.requireNonNull(respondedAt, "respondedAt must not be null");
		this.status = InformationRequestStatus.RESPONDED;
	}

	public void close() {
		this.status = InformationRequestStatus.CLOSED;
	}

	public Long getId() {
		return id;
	}

	public Long getClaimId() {
		return claimId;
	}

	public Long getRequestedBy() {
		return requestedBy;
	}

	public String getRequestMessage() {
		return requestMessage;
	}

	public Instant getRequestedAt() {
		return requestedAt;
	}

	public String getResponseMessage() {
		return responseMessage;
	}

	public Long getRespondedBy() {
		return respondedBy;
	}

	public Instant getRespondedAt() {
		return respondedAt;
	}

	public InformationRequestStatus getStatus() {
		return status;
	}
}
