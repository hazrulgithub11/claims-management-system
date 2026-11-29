package com.claimsplatform.documents.infrastructure;

import com.claimsplatform.shared.config.AppProperties;
import com.claimsplatform.shared.error.NotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Component;

/**
 * Local filesystem implementation of {@link DocumentStorage} rooted at {@code APP_STORAGE_DIR} (ADR-0008).
 */
@Component
public class LocalDiskDocumentStorage implements DocumentStorage {

	private static final Logger log = LoggerFactory.getLogger(LocalDiskDocumentStorage.class);
	private static final Pattern SAFE_EXTENSION = Pattern.compile("^[a-z0-9]{1,10}$");

	private final Path rootDir;

	public LocalDiskDocumentStorage(AppProperties appProperties) {
		Objects.requireNonNull(appProperties, "appProperties must not be null");
		Path configuredRootDir = Path.of(appProperties.storage() != null ? appProperties.storage().dir() : "./data/uploads");
		this.rootDir = configuredRootDir.toAbsolutePath().normalize();
		initializeRootDirectory(this.rootDir);
	}

	@Override
	public String store(Long claimId, String extension, InputStream content) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		Objects.requireNonNull(extension, "extension must not be null");
		Objects.requireNonNull(content, "content must not be null");
		if (claimId <= 0) {
			throw new IllegalArgumentException("claimId must be positive");
		}

		String safeExt = extension.trim().toLowerCase(Locale.ROOT);
		if (!SAFE_EXTENSION.matcher(safeExt).matches()) {
			throw new IllegalArgumentException("Invalid file extension: " + extension);
		}

		String relativeKey = claimId + "/" + UUID.randomUUID() + "." + safeExt;
		Path targetPath = resolveSafe(relativeKey);
		try {
			Files.createDirectories(targetPath.getParent());
			Files.copy(content, targetPath, StandardCopyOption.REPLACE_EXISTING);
			return relativeKey;
		} catch (IOException ex) {
			throw new UncheckedIOException("Failed to write document to storage path " + relativeKey, ex);
		}
	}

	@Override
	public Resource load(String storagePath) {
		Path resolved = resolveSafe(storagePath);
		if (!Files.isRegularFile(resolved) || !Files.isReadable(resolved)) {
			throw new NotFoundException("DOCUMENT_NOT_FOUND", "Document content could not be found.");
		}
		try {
			Resource resource = new UrlResource(resolved.toUri());
			if (!resource.exists() || !resource.isReadable()) {
				throw new NotFoundException("DOCUMENT_NOT_FOUND", "Document content could not be read.");
			}
			return resource;
		} catch (MalformedURLException ex) {
			throw new IllegalStateException("Failed to build resource URI for stored document", ex);
		}
	}

	@Override
	public void delete(String storagePath) {
		if (storagePath == null || storagePath.isBlank()) {
			return;
		}
		try {
			Path resolved = resolveSafe(storagePath);
			Files.deleteIfExists(resolved);
		} catch (IllegalArgumentException ex) {
			log.warn("Refused to delete invalid storage path '{}'", storagePath, ex);
		} catch (IOException ex) {
			log.warn("Best-effort cleanup failed for storage path '{}'", storagePath, ex);
		}
	}

	Path resolveSafe(String relativePath) {
		if (relativePath == null || relativePath.isBlank()) {
			throw new IllegalArgumentException("Storage path must not be blank");
		}
		String normalisedSeparators = relativePath.replace('\\', '/');
		Path candidate = Path.of(normalisedSeparators);
		if (candidate.isAbsolute()) {
			throw new IllegalArgumentException("Absolute storage paths are not permitted");
		}
		Path resolved = rootDir.resolve(candidate).normalize();
		if (!resolved.startsWith(rootDir) || resolved.equals(rootDir)) {
			throw new IllegalArgumentException("Storage path escapes root directory");
		}
		return resolved;
	}

	public Path getRootDir() {
		return rootDir;
	}

	private static void initializeRootDirectory(Path dir) {
		try {
			if (Files.exists(dir) && !Files.isDirectory(dir)) {
				throw new IllegalStateException(
						"Document storage path exists and is not a directory: " + dir
				);
			}
			Files.createDirectories(dir);
		} catch (IOException ex) {
			throw new IllegalStateException(
					"Failed to create document storage directory: " + dir,
					ex
			);
		}
		if (!Files.isDirectory(dir) || !Files.isWritable(dir)) {
			throw new IllegalStateException(
					"Document storage directory is not writable: " + dir
			);
		}
	}
}
