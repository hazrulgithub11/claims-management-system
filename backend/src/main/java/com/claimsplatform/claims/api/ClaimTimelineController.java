package com.claimsplatform.claims.api;

import com.claimsplatform.claims.api.dto.TimelineEventResponse;
import com.claimsplatform.claims.application.ClaimTimelineService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/claims/{claimId}")
public class ClaimTimelineController {

	private final ClaimTimelineService claimTimelineService;

	public ClaimTimelineController(ClaimTimelineService claimTimelineService) {
		this.claimTimelineService = claimTimelineService;
	}

	@GetMapping("/timeline")
	public ResponseEntity<List<TimelineEventResponse>> getTimeline(@PathVariable Long claimId) {
		return ResponseEntity.ok(claimTimelineService.getTimeline(claimId));
	}
}
