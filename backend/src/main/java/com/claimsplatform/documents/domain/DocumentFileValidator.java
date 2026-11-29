package com.claimsplatform.documents.domain;

import com.claimsplatform.shared.error.BadRequestException;
import com.claimsplatform.shared.error.FileTooLargeException;
import com.claimsplatform.shared.error.UnsupportedFileTypeException;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure domain validator for uploaded claim documents: size limit, filename sanitisation,
 * MIME/extension whitelist, and magic-byte sniffing (document-management.md §4–§5, OQ-08).
 */
public final class DocumentFileValidator {

	public static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;
	public static final int MAX_FILENAME_LENGTH = 255;
	public static final int MAX_DOCUMENTS_PER_CLAIM = 20;

	public static final String MIME_PDF = "application/pdf";
	public static final String MIME_JPEG = "image/jpeg";
	public static final String MIME_PNG = "image/png";

	private static final Map<String, Set<String>> ALLOWED_EXTENSIONS_BY_MIME = Map.of(
			MIME_PDF, Set.of("pdf"),
			MIME_JPEG, Set.of("jpg", "jpeg"),
			MIME_PNG, Set.of("png")
	);

	private static final byte[] PDF_MAGIC = new byte[] { 0x25, 0x50, 0x44, 0x46 }; // %PDF
	private static final byte[] JPEG_MAGIC = new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };
	private static final byte[] PNG_MAGIC = new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47 }; // \x89PNG

	private DocumentFileValidator() {
	}

	public record ValidatedDocument(String sanitisedFileName, String mimeType, String extension) {
	}

	/**
	 * Validates size, filename, MIME type, extension whitelist, and file magic bytes.
	 */
	public static ValidatedDocument validate(
			String originalFilename,
			String rawContentType,
			long sizeBytes,
			byte[] headerBytes
	) {
		if (sizeBytes <= 0) {
			throw BadRequestException.fieldError("file", "Uploaded file must not be empty.");
		}
		if (sizeBytes > MAX_FILE_SIZE_BYTES) {
			throw new FileTooLargeException("Uploaded file exceeds the maximum allowed size of 10 MB.");
		}

		String mimeType = normaliseMimeType(rawContentType);
		Set<String> allowedExtensions = ALLOWED_EXTENSIONS_BY_MIME.get(mimeType);
		if (allowedExtensions == null) {
			throw new UnsupportedFileTypeException(
					"Unsupported file type. Allowed types are PDF, JPEG, and PNG."
			);
		}

		String sanitisedName = sanitiseFilename(originalFilename);
		String extension = extractExtension(sanitisedName);
		if (extension == null || !allowedExtensions.contains(extension)) {
			throw new UnsupportedFileTypeException(
					"File extension does not match an allowed type (PDF, JPEG, PNG)."
			);
		}

		if (!matchesMagicBytes(mimeType, headerBytes)) {
			throw new UnsupportedFileTypeException(
					"File content does not match the declared file type (" + mimeType + ")."
			);
		}

		return new ValidatedDocument(sanitisedName, mimeType, extension);
	}

	/**
	 * Strips directory paths, control characters, and quotes, and enforces the 255-character DB limit.
	 */
	public static String sanitiseFilename(String originalFilename) {
		if (originalFilename == null) {
			return "";
		}
		// Extract basename across both POSIX and Windows separators so path prefixes never survive.
		int lastSlash = Math.max(originalFilename.lastIndexOf('/'), originalFilename.lastIndexOf('\\'));
		String baseName = lastSlash >= 0 ? originalFilename.substring(lastSlash + 1) : originalFilename;

		StringBuilder cleaned = new StringBuilder(baseName.length());
		for (int i = 0; i < baseName.length(); i++) {
			char ch = baseName.charAt(i);
			if (ch <= 0x1F || ch == 0x7F || ch == '"' || ch == '/' || ch == '\\') {
				continue;
			}
			cleaned.append(ch);
		}

		String result = cleaned.toString().trim();
		while (result.startsWith(".")) {
			result = result.substring(1).trim();
		}
		if (result.isEmpty()) {
			return "";
		}

		if (result.length() <= MAX_FILENAME_LENGTH) {
			return result;
		}

		int lastDot = result.lastIndexOf('.');
		if (lastDot > 0 && lastDot < result.length() - 1) {
			String suffix = result.substring(lastDot);
			if (suffix.length() < MAX_FILENAME_LENGTH) {
				String stem = result.substring(0, MAX_FILENAME_LENGTH - suffix.length());
				return stem + suffix;
			}
		}
		return result.substring(0, MAX_FILENAME_LENGTH);
	}

	public static String extractExtension(String filename) {
		if (filename == null || filename.isBlank()) {
			return null;
		}
		int lastDot = filename.lastIndexOf('.');
		if (lastDot <= 0 || lastDot == filename.length() - 1) {
			return null;
		}
		return filename.substring(lastDot + 1).toLowerCase(Locale.ROOT);
	}

	public static boolean matchesMagicBytes(String mimeType, byte[] headerBytes) {
		if (mimeType == null || headerBytes == null) {
			return false;
		}
		return switch (mimeType) {
			case MIME_PDF -> startsWith(headerBytes, PDF_MAGIC);
			case MIME_JPEG -> startsWith(headerBytes, JPEG_MAGIC);
			case MIME_PNG -> startsWith(headerBytes, PNG_MAGIC);
			default -> false;
		};
	}

	private static String normaliseMimeType(String rawContentType) {
		if (rawContentType == null || rawContentType.isBlank()) {
			return "";
		}
		int semicolon = rawContentType.indexOf(';');
		String base = semicolon >= 0 ? rawContentType.substring(0, semicolon) : rawContentType;
		return base.trim().toLowerCase(Locale.ROOT);
	}

	private static boolean startsWith(byte[] data, byte[] prefix) {
		if (data.length < prefix.length) {
			return false;
		}
		for (int i = 0; i < prefix.length; i++) {
			if (data[i] != prefix[i]) {
				return false;
			}
		}
		return true;
	}
}
