package com.claimsplatform.assignments.api;

import com.claimsplatform.assignments.api.dto.ClaimAssignmentResponse;
import com.claimsplatform.assignments.api.dto.ReassignClaimRequest;
import com.claimsplatform.assignments.api.dto.ReleaseClaimRequest;
import com.claimsplatform.assignments.application.AssignmentService;
import com.claimsplatform.claims.api.dto.ClaimDetailResponse;
import com.claimsplatform.claims.api.dto.ClaimSummaryResponse;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.shared.api.PageResponse;
import jakarta.validation.Valid;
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
@RequestMapping("/api")
public class AssignmentController {

	private final AssignmentService assignmentService;

	public AssignmentController(AssignmentService assignmentService) {
		this.assignmentService = assignmentService;
	}

	@GetMapping("/assignments/queue")
	public ResponseEntity<PageResponse<ClaimSummaryResponse>> getSharedQueue(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(required = false) ClaimType type,
			@RequestParam(required = false) String market
	) {
		return ResponseEntity.ok(assignmentService.getSharedQueue(page, size, type, market));
	}

	@PostMapping("/claims/{id}/assign")
	public ResponseEntity<ClaimDetailResponse> pickUpClaim(@PathVariable Long id) {
		return ResponseEntity.ok(assignmentService.pickUpClaim(id));
	}

	@PostMapping("/claims/{id}/release")
	public ResponseEntity<ClaimDetailResponse> releaseClaim(
			@PathVariable Long id,
			@Valid @RequestBody ReleaseClaimRequest request
	) {
		return ResponseEntity.ok(assignmentService.releaseClaim(id, request));
	}

	@PostMapping("/claims/{id}/reassign")
	public ResponseEntity<ClaimDetailResponse> reassignClaim(
			@PathVariable Long id,
			@Valid @RequestBody ReassignClaimRequest request
	) {
		return ResponseEntity.ok(assignmentService.reassignClaim(id, request));
	}

	@GetMapping("/claims/{id}/assignments")
	public ResponseEntity<List<ClaimAssignmentResponse>> getAssignmentHistory(@PathVariable Long id) {
		return ResponseEntity.ok(assignmentService.getAssignmentHistory(id));
	}
}
