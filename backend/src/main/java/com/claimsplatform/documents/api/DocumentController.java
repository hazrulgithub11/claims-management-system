package com.claimsplatform.documents.api;

import com.claimsplatform.documents.api.dto.DocumentResponse;
import com.claimsplatform.documents.application.DocumentDownload;
import com.claimsplatform.documents.application.DocumentService;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/claims/{claimId}/documents")
public class DocumentController {

	private final DocumentService documentService;

	public DocumentController(DocumentService documentService) {
		this.documentService = documentService;
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<DocumentResponse> uploadDocument(
			@PathVariable Long claimId,
			@RequestPart("file") MultipartFile file
	) {
		DocumentResponse uploaded = documentService.uploadDocument(claimId, file);
		URI location = URI.create("/api/claims/" + claimId + "/documents/" + uploaded.id() + "/content");
		return ResponseEntity.created(location).body(uploaded);
	}

	@GetMapping
	public ResponseEntity<List<DocumentResponse>> listDocuments(@PathVariable Long claimId) {
		return ResponseEntity.ok(documentService.listDocuments(claimId));
	}

	@GetMapping("/{documentId}/content")
	public ResponseEntity<Resource> downloadDocument(
			@PathVariable Long claimId,
			@PathVariable Long documentId
	) {
		DocumentDownload download = documentService.downloadDocument(claimId, documentId);
		ContentDisposition disposition = buildContentDisposition(download.fileName());

		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(download.fileType()))
				.contentLength(download.sizeBytes())
				.header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
				.header("X-Content-Type-Options", "nosniff")
				.body(download.resource());
	}

	private static ContentDisposition buildContentDisposition(String fileName) {
		boolean asciiPrintable = fileName.chars().allMatch(c -> c >= 0x20 && c <= 0x7E);
		if (asciiPrintable) {
			return ContentDisposition.attachment().filename(fileName).build();
		}
		return ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build();
	}
}
