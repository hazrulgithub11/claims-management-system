package com.claimsplatform.decisions.api;

import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.decisions.api.dto.ApproveClaimRequest;
import com.claimsplatform.decisions.api.dto.RejectClaimRequest;
import com.claimsplatform.decisions.api.dto.SettleClaimRequest;
import com.claimsplatform.decisions.application.DecisionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/claims/{claimId}")
public class DecisionController {

	private final DecisionService decisionService;

	public DecisionController(DecisionService decisionService) {
		this.decisionService = decisionService;
	}

	@PostMapping("/approve")
	public ResponseEntity<ClaimDetailResponse> approveClaim(
			@PathVariable Long claimId,
			@Valid @RequestBody ApproveClaimRequest request
	) {
		return ResponseEntity.ok(decisionService.approveClaim(claimId, request));
	}

	@PostMapping("/reject")
	public ResponseEntity<ClaimDetailResponse> rejectClaim(
			@PathVariable Long claimId,
			@Valid @RequestBody RejectClaimRequest request
	) {
		return ResponseEntity.ok(decisionService.rejectClaim(claimId, request));
	}

	@PostMapping("/settle")
	public ResponseEntity<ClaimDetailResponse> settleClaim(
			@PathVariable Long claimId,
			@Valid @RequestBody(required = false) SettleClaimRequest request
	) {
		return ResponseEntity.ok(decisionService.settleClaim(claimId, request));
	}
}
