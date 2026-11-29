package com.claimsplatform.documents.application;

import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.claims.application.ClaimLifecycleService;
import com.claimsplatform.claims.application.ClaimService;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.documents.api.dto.DocumentAttachmentResponse;
import com.claimsplatform.documents.api.dto.DocumentResponse;
import com.claimsplatform.documents.domain.ClaimDocument;
import com.claimsplatform.documents.domain.DocumentFileValidator;
import com.claimsplatform.documents.domain.DocumentFileValidator.ValidatedDocument;
import com.claimsplatform.documents.infrastructure.ClaimDocumentRepository;
import com.claimsplatform.documents.infrastructure.DocumentStorage;
import com.claimsplatform.shared.api.PersonSummaryResponse;
import com.claimsplatform.shared.error.BadRequestException;
import com.claimsplatform.shared.error.ConflictException;
import com.claimsplatform.shared.error.FileTooLargeException;
import com.claimsplatform.shared.error.NotFoundException;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import com.claimsplatform.users.application.UserService;
import com.claimsplatform.users.domain.User;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.core.io.Resource;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/**
 * Application service for claim document upload, listing, streamed download, and information-request linking.
 */
@Service
public class DocumentService {

	public static final String DOCUMENTS_LOCKED_CODE = "DOCUMENTS_LOCKED";
	public static final String DOCUMENT_LIMIT_REACHED_CODE = "DOCUMENT_LIMIT_REACHED";
	public static final String DOCUMENT_NOT_FOUND_CODE = "DOCUMENT_NOT_FOUND";

	private final ClaimLifecycleService claimLifecycleService;
	private final ClaimService claimService;
	private final ClaimDocumentRepository claimDocumentRepository;
	private final DocumentStorage documentStorage;
	private final UserService userService;
	private final AuditService auditService;
	private final CurrentUserProvider currentUserProvider;
	private final Clock clock;

	public DocumentService(
			ClaimLifecycleService claimLifecycleService,
			ClaimService claimService,
			ClaimDocumentRepository claimDocumentRepository,
			DocumentStorage documentStorage,
			UserService userService,
			AuditService auditService,
			CurrentUserProvider currentUserProvider,
			Clock clock
	) {
		this.claimLifecycleService = claimLifecycleService;
		this.claimService = claimService;
		this.claimDocumentRepository = claimDocumentRepository;
		this.documentStorage = documentStorage;
		this.userService = userService;
		this.auditService = auditService;
		this.currentUserProvider = currentUserProvider;
		this.clock = clock;
	}

	/**
	 * DOC-1 / DOC-4 / DOC-5 / DOC-6 / OQ-08 / OQ-11: uploads a supporting document for the owning claimant.
	 */
	@PreAuthorize("hasRole('CLAIMANT')")
	@Transactional
	public DocumentResponse uploadDocument(Long claimId, MultipartFile file) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Claim claim = claimLifecycleService.getRequiredById(claimId);
		if (!Objects.equals(claim.getClaimantId(), currentUser.id())) {
			throw new NotFoundException("Claim " + claimId + " not found.");
		}
		if (!claim.getStatus().allowsDocumentUpload()) {
			throw new ConflictException(
					DOCUMENTS_LOCKED_CODE,
					"Documents cannot be uploaded while the claim is in status " + claim.getStatus() + "."
			);
		}
		long existingCount = claimDocumentRepository.countByClaimId(claimId);
		if (existingCount >= DocumentFileValidator.MAX_DOCUMENTS_PER_CLAIM) {
			throw new ConflictException(
					DOCUMENT_LIMIT_REACHED_CODE,
					"A claim may have at most " + DocumentFileValidator.MAX_DOCUMENTS_PER_CLAIM + " documents."
			);
		}

		if (file == null || file.isEmpty() || file.getSize() <= 0) {
			throw BadRequestException.fieldError("file", "Uploaded file must not be empty.");
		}
		if (file.getSize() > DocumentFileValidator.MAX_FILE_SIZE_BYTES) {
			throw new FileTooLargeException("Uploaded file exceeds the maximum allowed size of 10 MB.");
		}

		ValidatedDocument validated;
		String storagePath;
		try (InputStream rawStream = file.getInputStream();
				BufferedInputStream buffered = new BufferedInputStream(rawStream)) {
			buffered.mark(16);
			byte[] header = buffered.readNBytes(8);
			buffered.reset();
			validated = DocumentFileValidator.validate(
					file.getOriginalFilename(),
					file.getContentType(),
					file.getSize(),
					header
			);
			storagePath = documentStorage.store(claimId, validated.extension(), buffered);
		} catch (IOException ex) {
			throw new UncheckedIOException("Failed to read uploaded file stream", ex);
		}

		registerRollbackCleanup(storagePath);

		try {
			ClaimDocument document = new ClaimDocument(
					claimId,
					currentUser.id(),
					validated.sanitisedFileName(),
					validated.mimeType(),
					file.getSize(),
					storagePath,
					Instant.now(clock)
			);
			ClaimDocument saved = claimDocumentRepository.saveAndFlush(document);

			Map<String, Object> auditDetails = new LinkedHashMap<>();
			auditDetails.put("documentId", saved.getId());
			auditDetails.put("fileName", saved.getFileName());
			auditService.record(
					AuditEntityType.CLAIM,
					claimId,
					AuditAction.DOCUMENT_UPLOADED,
					currentUser,
					auditDetails
			);

			return new DocumentResponse(
					saved.getId(),
					saved.getFileName(),
					saved.getFileType(),
					saved.getSizeBytes(),
					new PersonSummaryResponse(currentUser.id(), currentUser.name()),
					saved.getUploadedAt(),
					saved.getInformationRequestId()
			);
		} catch (RuntimeException ex) {
			documentStorage.delete(storagePath);
			throw ex;
		}
	}

	/**
	 * DOC-2 / DOC-3: lists all documents for a readable claim ordered oldest first.
	 */
	@Transactional(readOnly = true)
	public List<DocumentResponse> listDocuments(Long claimId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();
		claimService.requireReadableClaim(claimId, currentUser);

		List<ClaimDocument> documents = claimDocumentRepository.findByClaimIdOrderByUploadedAtAscIdAsc(claimId);
		if (documents.isEmpty()) {
			return List.of();
		}

		Set<Long> uploaderIds = new LinkedHashSet<>();
		for (ClaimDocument doc : documents) {
			uploaderIds.add(doc.getUploadedBy());
		}
		Map<Long, User> usersById = userService.findAllByIds(uploaderIds);

		return documents.stream()
				.map(doc -> toDocumentResponse(doc, usersById))
				.toList();
	}

	/**
	 * DOC-2 / DOC-3: resolves a streamable document download after verifying claim readability and ownership.
	 */
	@Transactional(readOnly = true)
	public DocumentDownload downloadDocument(Long claimId, Long documentId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(documentId, "documentId must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();
		claimService.requireReadableClaim(claimId, currentUser);

		ClaimDocument document = claimDocumentRepository.findByIdAndClaimId(documentId, claimId)
				.orElseThrow(() -> new NotFoundException(
						DOCUMENT_NOT_FOUND_CODE,
						"Document " + documentId + " not found for claim " + claimId + "."
				));

		Resource resource = documentStorage.load(document.getStoragePath());
		return new DocumentDownload(
				document.getFileName(),
				document.getFileType(),
				document.getSizeBytes(),
				resource
		);
	}

	/**
	 * ASM-9: links previously uploaded claimant documents on the same claim to an information request.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public List<Long> linkDocumentsToInformationRequest(
			Long claimId,
			Long claimantId,
			Long informationRequestId,
			Collection<Long> documentIds
	) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(claimantId, "claimantId must not be null");
		Objects.requireNonNull(informationRequestId, "informationRequestId must not be null");

		if (documentIds == null || documentIds.isEmpty()) {
			return List.of();
		}

		Set<Long> uniqueIds = new LinkedHashSet<>();
		for (Long docId : documentIds) {
			if (docId == null || docId <= 0) {
				throw BadRequestException.fieldError("documentIds", "Document IDs must be positive integers.");
			}
			uniqueIds.add(docId);
		}

		List<ClaimDocument> matched = claimDocumentRepository.findByClaimIdAndIdIn(claimId, uniqueIds);
		if (matched.size() != uniqueIds.size()) {
			throw BadRequestException.fieldError(
					"documentIds",
					"All documentIds must refer to documents uploaded to this claim."
			);
		}

		Map<Long, ClaimDocument> byId = new LinkedHashMap<>();
		for (ClaimDocument doc : matched) {
			if (!Objects.equals(doc.getUploadedBy(), claimantId)) {
				throw BadRequestException.fieldError(
						"documentIds",
						"All linked documents must have been uploaded by the claimant."
				);
			}
			if (doc.getInformationRequestId() != null && !Objects.equals(doc.getInformationRequestId(), informationRequestId)) {
				throw BadRequestException.fieldError(
						"documentIds",
						"Document " + doc.getId() + " is already linked to another information request."
				);
			}
			byId.put(doc.getId(), doc);
		}

		List<Long> linkedIds = new ArrayList<>(uniqueIds.size());
		for (Long docId : uniqueIds) {
			ClaimDocument doc = byId.get(docId);
			doc.linkToInformationRequest(informationRequestId);
			linkedIds.add(doc.getId());
		}
		claimDocumentRepository.saveAllAndFlush(matched);
		return List.copyOf(linkedIds);
	}

	/**
	 * Batch-fetches lightweight attachment summaries grouped by information request id.
	 */
	@Transactional(readOnly = true)
	public Map<Long, List<DocumentAttachmentResponse>> findAttachmentsByInformationRequestIds(
			Collection<Long> informationRequestIds
	) {
		if (informationRequestIds == null || informationRequestIds.isEmpty()) {
			return Map.of();
		}
		List<ClaimDocument> documents = claimDocumentRepository
				.findByInformationRequestIdInOrderByUploadedAtAscIdAsc(informationRequestIds);
		if (documents.isEmpty()) {
			return Map.of();
		}
		Map<Long, List<DocumentAttachmentResponse>> grouped = new LinkedHashMap<>();
		for (ClaimDocument doc : documents) {
			grouped.computeIfAbsent(doc.getInformationRequestId(), ignored -> new ArrayList<>())
					.add(new DocumentAttachmentResponse(doc.getId(), doc.getFileName()));
		}
		return grouped;
	}

	private DocumentResponse toDocumentResponse(ClaimDocument doc, Map<Long, User> usersById) {
		User uploader = usersById.get(doc.getUploadedBy());
		String uploaderName = uploader != null ? uploader.getName() : "Unknown user";
		return new DocumentResponse(
				doc.getId(),
				doc.getFileName(),
				doc.getFileType(),
				doc.getSizeBytes(),
				new PersonSummaryResponse(doc.getUploadedBy(), uploaderName),
				doc.getUploadedAt(),
				doc.getInformationRequestId()
		);
	}

	private void registerRollbackCleanup(String storagePath) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int status) {
					if (status != STATUS_COMMITTED) {
						documentStorage.delete(storagePath);
					}
				}
			});
		}
	}
}
