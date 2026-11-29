package com.claimsplatform.claims.api;

import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.api.dto.InformationRequestResponse;
import com.claimsplatform.claims.api.dto.RequestInformationRequest;
import com.claimsplatform.claims.api.dto.RespondInformationRequest;
import com.claimsplatform.claims.application.InformationRequestService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/claims/{claimId}")
public class InformationRequestController {

	private final InformationRequestService informationRequestService;

	public InformationRequestController(InformationRequestService informationRequestService) {
		this.informationRequestService = informationRequestService;
	}

	@PostMapping("/request-information")
	public ResponseEntity<ClaimDetailResponse> requestInformation(
			@PathVariable Long claimId,
			@Valid @RequestBody RequestInformationRequest request
	) {
		return ResponseEntity.ok(informationRequestService.requestInformation(claimId, request));
	}

	@PostMapping("/respond-information")
	public ResponseEntity<ClaimDetailResponse> respondInformation(
			@PathVariable Long claimId,
			@Valid @RequestBody RespondInformationRequest request
	) {
		return ResponseEntity.ok(informationRequestService.respondInformation(claimId, request));
	}

	@GetMapping("/information-requests")
	public ResponseEntity<List<InformationRequestResponse>> listInformationRequests(@PathVariable Long claimId) {
		return ResponseEntity.ok(informationRequestService.listInformationRequests(claimId));
	}
}
