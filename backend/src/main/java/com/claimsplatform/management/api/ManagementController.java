package com.claimsplatform.management.api;

import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.management.api.dto.LiabilityExposureResponse;
import com.claimsplatform.management.api.dto.ManagementDashboardResponse;
import com.claimsplatform.management.api.dto.TeamPerformanceResponse;
import com.claimsplatform.management.api.dto.TeamWorkloadResponse;
import com.claimsplatform.management.application.ManagementService;
import com.claimsplatform.management.domain.LiabilityGroupBy;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/management")
public class ManagementController {

	private final ManagementService managementService;

	public ManagementController(ManagementService managementService) {
		this.managementService = managementService;
	}

	@GetMapping("/dashboard")
	public ResponseEntity<ManagementDashboardResponse> getDashboard() {
		return ResponseEntity.ok(managementService.getDashboard());
	}

	@GetMapping("/workload")
	public ResponseEntity<TeamWorkloadResponse> getWorkload() {
		return ResponseEntity.ok(managementService.getWorkload());
	}

	@GetMapping("/liability-exposure")
	public ResponseEntity<LiabilityExposureResponse> getLiabilityExposure(
			@RequestParam(defaultValue = "none") String groupBy,
			@RequestParam(required = false) String market,
			@RequestParam(required = false) ClaimType claimType
	) {
		return ResponseEntity.ok(managementService.getLiabilityExposure(
				LiabilityGroupBy.parse(groupBy),
				market,
				claimType
		));
	}

	@GetMapping("/performance")
	public ResponseEntity<TeamPerformanceResponse> getPerformance(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
	) {
		return ResponseEntity.ok(managementService.getPerformance(from, to));
	}
}
