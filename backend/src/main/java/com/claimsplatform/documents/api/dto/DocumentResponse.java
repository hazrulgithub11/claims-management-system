package com.claimsplatform.documents.api.dto;

import com.claimsplatform.shared.api.PersonSummaryResponse;
import java.time.Instant;

public record DocumentResponse(
		Long id,
		String fileName,
		String fileType,
		long sizeBytes,
		PersonSummaryResponse uploadedBy,
		Instant uploadedAt,
		Long informationRequestId
) {
}
