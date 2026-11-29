package com.claimsplatform.documents.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.claimsplatform.documents.domain.DocumentFileValidator.ValidatedDocument;
import com.claimsplatform.shared.error.BadRequestException;
import com.claimsplatform.shared.error.FileTooLargeException;
import com.claimsplatform.shared.error.UnsupportedFileTypeException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class DocumentFileValidatorTest {

	private static final byte[] PDF_BYTES = "%PDF-1.7\n...".getBytes(StandardCharsets.US_ASCII);
	private static final byte[] JPEG_BYTES = new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00 };
	private static final byte[] PNG_BYTES = new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };

	@Test
	void acceptsValidPdfJpegAndPngWithMatchingMagicBytes() {
		ValidatedDocument pdf = DocumentFileValidator.validate(
				"police-report.pdf", "application/pdf", 1024, PDF_BYTES
		);
		assertThat(pdf.sanitisedFileName()).isEqualTo("police-report.pdf");
		assertThat(pdf.mimeType()).isEqualTo("application/pdf");
		assertThat(pdf.extension()).isEqualTo("pdf");

		ValidatedDocument jpg = DocumentFileValidator.validate(
				"damage.JPG", "image/jpeg; charset=binary", 2048, JPEG_BYTES
		);
		assertThat(jpg.sanitisedFileName()).isEqualTo("damage.JPG");
		assertThat(jpg.mimeType()).isEqualTo("image/jpeg");
		assertThat(jpg.extension()).isEqualTo("jpg");

		ValidatedDocument jpeg = DocumentFileValidator.validate(
				"front.jpeg", "IMAGE/JPEG", DocumentFileValidator.MAX_FILE_SIZE_BYTES, JPEG_BYTES
		);
		assertThat(jpeg.extension()).isEqualTo("jpeg");

		ValidatedDocument png = DocumentFileValidator.validate(
				"diagram.png", "image/png", 512, PNG_BYTES
		);
		assertThat(png.mimeType()).isEqualTo("image/png");
		assertThat(png.extension()).isEqualTo("png");
	}

	@Test
	void rejectsEmptyAndOversizedFiles() {
		assertThatThrownBy(() -> DocumentFileValidator.validate("a.pdf", "application/pdf", 0, PDF_BYTES))
				.isInstanceOf(BadRequestException.class);

		assertThatThrownBy(() -> DocumentFileValidator.validate(
				"huge.pdf",
				"application/pdf",
				DocumentFileValidator.MAX_FILE_SIZE_BYTES + 1,
				PDF_BYTES
		))
				.isInstanceOf(FileTooLargeException.class);
	}

	@Test
	void rejectsDisallowedMimeMismatchedExtensionOrSpoofedMagicBytes() {
		// Disallowed MIME
		assertThatThrownBy(() -> DocumentFileValidator.validate("virus.exe", "application/octet-stream", 100, new byte[] { 'M', 'Z', 0, 0 }))
				.isInstanceOf(UnsupportedFileTypeException.class);

		// Disallowed extension with valid MIME & magic bytes
		assertThatThrownBy(() -> DocumentFileValidator.validate("virus.exe", "application/pdf", 100, PDF_BYTES))
				.isInstanceOf(UnsupportedFileTypeException.class);

		// Mismatched extension for MIME (jpg with application/pdf)
		assertThatThrownBy(() -> DocumentFileValidator.validate("photo.jpg", "application/pdf", 100, PDF_BYTES))
				.isInstanceOf(UnsupportedFileTypeException.class);

		// Spoofed magic bytes (plain text claiming to be PDF)
		assertThatThrownBy(() -> DocumentFileValidator.validate(
				"fake.pdf",
				"application/pdf",
				20,
				"not a real pdf file".getBytes(StandardCharsets.UTF_8)
		))
				.isInstanceOf(UnsupportedFileTypeException.class);

		// PNG bytes claiming to be JPEG
		assertThatThrownBy(() -> DocumentFileValidator.validate("fake.jpg", "image/jpeg", 20, PNG_BYTES))
				.isInstanceOf(UnsupportedFileTypeException.class);
	}

	@Test
	void sanitisesPathTraversalControlCharsQuotesAndOverlongFilenames() {
		assertThat(DocumentFileValidator.sanitiseFilename("../../etc/police-report.pdf"))
				.isEqualTo("police-report.pdf");
		assertThat(DocumentFileValidator.sanitiseFilename("C:\\Users\\claimant\\photo.jpg"))
				.isEqualTo("photo.jpg");
		assertThat(DocumentFileValidator.sanitiseFilename("my\r\n\"bad\"\0file.png"))
				.isEqualTo("mybadfile.png");
		assertThat(DocumentFileValidator.sanitiseFilename("...leading-dots.pdf"))
				.isEqualTo("leading-dots.pdf");

		String longStem = "a".repeat(300);
		String truncated = DocumentFileValidator.sanitiseFilename(longStem + ".pdf");
		assertThat(truncated).hasSize(255);
		assertThat(truncated).endsWith(".pdf");
	}
}
