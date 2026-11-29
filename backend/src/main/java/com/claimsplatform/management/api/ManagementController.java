package com.claimsplatform.management.api;

import com.claimsplatform.management.api.dto.ManagementDashboardResponse;
import com.claimsplatform.management.api.dto.TeamWorkloadResponse;
import com.claimsplatform.management.application.ManagementService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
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
}
