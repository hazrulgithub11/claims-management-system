package com.claimsplatform.claims.application;

import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.api.dto.InformationRequestResponse;
import com.claimsplatform.claims.api.dto.RequestInformationRequest;
import com.claimsplatform.claims.api.dto.RespondInformationRequest;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimInformationRequest;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.InformationRequestStatus;
import com.claimsplatform.claims.infrastructure.ClaimInformationRequestRepository;
import com.claimsplatform.documents.api.dto.DocumentAttachmentResponse;
import com.claimsplatform.documents.application.DocumentService;
import com.claimsplatform.shared.api.PersonSummaryResponse;
import com.claimsplatform.shared.error.ConflictException;
import com.claimsplatform.shared.error.ForbiddenOperationException;
import com.claimsplatform.shared.error.NotFoundException;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.shared.security.CurrentUserProvider;
import com.claimsplatform.users.application.UserService;
import com.claimsplatform.users.domain.User;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for the officer-to-claimant information request and response loop (claim-assessment.md AC 1–4).
 */
@Service
public class InformationRequestService {

	private final ClaimLifecycleService claimLifecycleService;
	private final ClaimService claimService;
	private final ClaimInformationRequestRepository informationRequestRepository;
	private final DocumentService documentService;
	private final UserService userService;
	private final AuditService auditService;
	private final CurrentUserProvider currentUserProvider;
	private final Clock clock;

	public InformationRequestService(
			ClaimLifecycleService claimLifecycleService,
			ClaimService claimService,
			ClaimInformationRequestRepository informationRequestRepository,
			DocumentService documentService,
			UserService userService,
			AuditService auditService,
			CurrentUserProvider currentUserProvider,
			Clock clock
	) {
		this.claimLifecycleService = claimLifecycleService;
		this.claimService = claimService;
		this.informationRequestRepository = informationRequestRepository;
		this.documentService = documentService;
		this.userService = userService;
		this.auditService = auditService;
		this.currentUserProvider = currentUserProvider;
		this.clock = clock;
	}

	/**
	 * ASM-3 / ASM-5: assigned officer requests additional information on an UNDER_REVIEW claim with same-tx audit.
	 */
	@PreAuthorize("hasRole('OFFICER')")
	@Transactional
	public ClaimDetailResponse requestInformation(Long claimId, RequestInformationRequest request) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(request, "request must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Claim existing = claimLifecycleService.getRequiredById(claimId);
		if (existing.getCurrentOfficerId() != null && !Objects.equals(existing.getCurrentOfficerId(), currentUser.id())) {
			throw new ForbiddenOperationException(
					ClaimService.CLAIM_NOT_ASSIGNED_TO_YOU_CODE,
					"This claim is not assigned to you."
			);
		}

		Claim updatedClaim = claimLifecycleService.requestInformation(claimId);

		Instant now = Instant.now(clock);
		ClaimInformationRequest infoRequest = new ClaimInformationRequest(
				claimId,
				currentUser.id(),
				request.message(),
				now
		);
		ClaimInformationRequest savedRequest;
		try {
			savedRequest = informationRequestRepository.saveAndFlush(infoRequest);
		} catch (DataIntegrityViolationException ex) {
			throw new ConflictException(
					"CONCURRENT_MODIFICATION",
					"An open information request already exists for this claim."
			);
		}

		Map<String, Object> auditDetails = new LinkedHashMap<>();
		auditDetails.put("fromStatus", ClaimStatus.UNDER_REVIEW.name());
		auditDetails.put("toStatus", ClaimStatus.INFORMATION_REQUESTED.name());
		auditDetails.put("requestId", savedRequest.getId());
		auditDetails.put("message", savedRequest.getRequestMessage());
		auditService.record(
				AuditEntityType.CLAIM,
				claimId,
				AuditAction.INFORMATION_REQUESTED,
				currentUser,
				auditDetails
		);

		return claimService.toClaimDetail(updatedClaim, currentUser);
	}

	/**
	 * ASM-2 / ASM-9: owning claimant responds to an OPEN information request, optionally linking uploaded documents.
	 */
	@PreAuthorize("hasRole('CLAIMANT')")
	@Transactional
	public ClaimDetailResponse respondInformation(Long claimId, RespondInformationRequest request) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(request, "request must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();

		Claim existing = claimLifecycleService.getRequiredById(claimId);
		if (!Objects.equals(existing.getClaimantId(), currentUser.id())) {
			throw new NotFoundException("Claim " + claimId + " not found.");
		}

		Claim updatedClaim = claimLifecycleService.provideInformation(claimId);

		ClaimInformationRequest openRequest = informationRequestRepository
				.findByClaimIdAndStatus(claimId, InformationRequestStatus.OPEN)
				.orElseThrow(() -> new ConflictException(
						"CONCURRENT_MODIFICATION",
						"There is no open information request for this claim."
				));

		Instant now = Instant.now(clock);
		openRequest.respond(currentUser.id(), request.message(), now);
		informationRequestRepository.saveAndFlush(openRequest);

		List<Long> linkedDocumentIds = documentService.linkDocumentsToInformationRequest(
				claimId,
				currentUser.id(),
				openRequest.getId(),
				request.documentIds()
		);

		Map<String, Object> auditDetails = new LinkedHashMap<>();
		auditDetails.put("fromStatus", ClaimStatus.INFORMATION_REQUESTED.name());
		auditDetails.put("toStatus", ClaimStatus.UNDER_REVIEW.name());
		auditDetails.put("requestId", openRequest.getId());
		auditDetails.put("documentIds", linkedDocumentIds);
		auditService.record(
				AuditEntityType.CLAIM,
				claimId,
				AuditAction.INFORMATION_PROVIDED,
				currentUser,
				auditDetails
		);

		return claimService.toClaimDetail(updatedClaim, currentUser);
	}

	/**
	 * ASM-2 / ASM-3 / OQ-10: lists all information requests for a readable claim oldest first, masking officer names for claimants.
	 */
	@Transactional(readOnly = true)
	public List<InformationRequestResponse> listInformationRequests(Long claimId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		CurrentUser currentUser = currentUserProvider.requireCurrentUser();
		claimService.requireReadableClaim(claimId, currentUser);

		List<ClaimInformationRequest> requests = informationRequestRepository
				.findByClaimIdOrderByRequestedAtAscIdAsc(claimId);
		if (requests.isEmpty()) {
			return List.of();
		}

		List<Long> requestIds = requests.stream().map(ClaimInformationRequest::getId).toList();
		Map<Long, List<DocumentAttachmentResponse>> attachmentsByRequestId =
				documentService.findAttachmentsByInformationRequestIds(requestIds);

		Map<Long, User> usersById;
		if (currentUser.isClaimant()) {
			usersById = Map.of();
		} else {
			Set<Long> requesterIds = new LinkedHashSet<>();
			for (ClaimInformationRequest item : requests) {
				requesterIds.add(item.getRequestedBy());
			}
			usersById = userService.findAllByIds(requesterIds);
		}

		return requests.stream()
				.map(item -> new InformationRequestResponse(
						item.getId(),
						item.getRequestMessage(),
						toRequesterSummary(item.getRequestedBy(), currentUser, usersById),
						item.getRequestedAt(),
						item.getResponseMessage(),
						item.getRespondedAt(),
						item.getStatus(),
						attachmentsByRequestId.getOrDefault(item.getId(), List.of())
				))
				.toList();
	}

	private PersonSummaryResponse toRequesterSummary(
			Long requestedById,
			CurrentUser viewer,
			Map<Long, User> usersById
	) {
		if (viewer.isClaimant()) {
			return new PersonSummaryResponse(null, ClaimResponseMapper.MASKED_OFFICER_NAME);
		}
		User user = usersById.get(requestedById);
		return new PersonSummaryResponse(requestedById, user != null ? user.getName() : "Unknown user");
	}
}
