package com.claimsplatform.documents.infrastructure;

import java.io.InputStream;
import org.springframework.core.io.Resource;

/**
 * Storage abstraction for claim document binaries so local disk can be replaced by object storage later (ADR-0008).
 */
public interface DocumentStorage {

	/**
	 * Persists document content under {@code <claimId>/<uuid>.<extension>} and returns the relative storage key.
	 */
	String store(Long claimId, String extension, InputStream content);

	/**
	 * Loads a stored document as a streamable Spring {@link Resource}.
	 */
	Resource load(String storagePath);

	/**
	 * Best-effort deletion used for cleanup if the surrounding database transaction fails.
	 */
	void delete(String storagePath);
}
