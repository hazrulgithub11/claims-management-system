package com.claimsplatform.claims.api;

import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.api.dto.ClaimSummaryResponse;
import com.claimsplatform.claims.api.dto.CreateClaimRequest;
import com.claimsplatform.claims.api.dto.WithdrawClaimRequest;
import com.claimsplatform.claims.application.ClaimListFilter;
import com.claimsplatform.claims.application.ClaimService;
import com.claimsplatform.claims.domain.ClaimStatus;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.shared.api.PageResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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

	@GetMapping
	public ResponseEntity<PageResponse<ClaimSummaryResponse>> listClaims(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(required = false) String sort,
			@RequestParam(required = false) List<ClaimStatus> status,
			@RequestParam(required = false) ClaimType type,
			@RequestParam(required = false) String market,
			@RequestParam(required = false) String q,
			@RequestParam(required = false) Long officerId,
			@RequestParam(required = false) String scope
	) {
		ClaimListFilter filter = new ClaimListFilter(page, size, sort, status, type, market, q, officerId, scope);
		return ResponseEntity.ok(claimService.listClaims(filter));
	}

	@GetMapping("/{id}")
	public ResponseEntity<ClaimDetailResponse> getClaim(@PathVariable Long id) {
		return ResponseEntity.ok(claimService.getClaim(id));
	}

	@PostMapping("/{id}/withdraw")
	public ResponseEntity<ClaimDetailResponse> withdrawClaim(
			@PathVariable Long id,
			@Valid @RequestBody WithdrawClaimRequest request
	) {
		return ResponseEntity.ok(claimService.withdrawClaim(id, request));
	}
}
