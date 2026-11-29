package com.claimsplatform.claims.api.dto;

import com.claimsplatform.claims.domain.InformationRequestStatus;
import com.claimsplatform.documents.api.dto.DocumentAttachmentResponse;
import com.claimsplatform.shared.api.PersonSummaryResponse;
import java.time.Instant;
import java.util.List;

public record InformationRequestResponse(
		Long id,
		String requestMessage,
		PersonSummaryResponse requestedBy,
		Instant requestedAt,
		String responseMessage,
		Instant respondedAt,
		InformationRequestStatus status,
		List<DocumentAttachmentResponse> documents
) {
}
