package com.claimsplatform.claims.api;

import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.api.dto.CreateClaimRequest;
import com.claimsplatform.claims.application.ClaimService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/claims")
public class ClaimController {

	private final ClaimService claimService;

	public ClaimController(ClaimService claimService) {
		this.claimService = claimService;
	}

	@PostMapping
	public ResponseEntity<ClaimDetailResponse> submitClaim(@Valid @RequestBody CreateClaimRequest request) {
		ClaimDetailResponse created = claimService.submitClaim(request);
		return ResponseEntity.created(URI.create("/api/claims/" + created.id())).body(created);
	}
}
