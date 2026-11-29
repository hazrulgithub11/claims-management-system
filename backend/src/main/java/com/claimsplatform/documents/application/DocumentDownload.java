package com.claimsplatform.documents.application;

import org.springframework.core.io.Resource;

public record DocumentDownload(
		String fileName,
		String fileType,
		long sizeBytes,
		Resource resource
) {
}
