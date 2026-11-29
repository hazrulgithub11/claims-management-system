package com.claimsplatform.documents.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "claim_documents")
public class ClaimDocument {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "claim_id", nullable = false, updatable = false)
	private Long claimId;

	@Column(name = "uploaded_by", nullable = false, updatable = false)
	private Long uploadedBy;

	@Column(name = "information_request_id")
	private Long informationRequestId;

	@Column(name = "file_name", nullable = false, length = 255)
	private String fileName;

	@Column(name = "file_type", nullable = false, length = 100)
	private String fileType;

	@Column(name = "size_bytes", nullable = false)
	private long sizeBytes;

	@Column(name = "storage_path", nullable = false, length = 500)
	private String storagePath;

	@Column(name = "uploaded_at", nullable = false, updatable = false)
	private Instant uploadedAt;

	protected ClaimDocument() {
	}

	public ClaimDocument(
			Long claimId,
			Long uploadedBy,
			String fileName,
			String fileType,
			long sizeBytes,
			String storagePath,
			Instant uploadedAt
	) {
		this.claimId = Objects.requireNonNull(claimId, "claimId must not be null");
		this.uploadedBy = Objects.requireNonNull(uploadedBy, "uploadedBy must not be null");
		this.fileName = Objects.requireNonNull(fileName, "fileName must not be null");
		this.fileType = Objects.requireNonNull(fileType, "fileType must not be null");
		this.sizeBytes = sizeBytes;
		this.storagePath = Objects.requireNonNull(storagePath, "storagePath must not be null");
		this.uploadedAt = Objects.requireNonNull(uploadedAt, "uploadedAt must not be null");
	}

	public void linkToInformationRequest(Long informationRequestId) {
		this.informationRequestId = Objects.requireNonNull(informationRequestId, "informationRequestId must not be null");
	}

	public Long getId() {
		return id;
	}

	public Long getClaimId() {
		return claimId;
	}

	public Long getUploadedBy() {
		return uploadedBy;
	}

	public Long getInformationRequestId() {
		return informationRequestId;
	}

	public String getFileName() {
		return fileName;
	}

	public String getFileType() {
		return fileType;
	}

	public long getSizeBytes() {
		return sizeBytes;
	}

	public String getStoragePath() {
		return storagePath;
	}

	public Instant getUploadedAt() {
		return uploadedAt;
	}
}
