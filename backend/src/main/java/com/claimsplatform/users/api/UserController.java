package com.claimsplatform.users.api;

import com.claimsplatform.assignments.application.AssignmentService;
import com.claimsplatform.users.api.dto.OfficerSummaryResponse;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

	private final AssignmentService assignmentService;

	public UserController(AssignmentService assignmentService) {
		this.assignmentService = assignmentService;
	}

	@GetMapping("/officers")
	public ResponseEntity<List<OfficerSummaryResponse>> listActiveOfficers() {
		return ResponseEntity.ok(assignmentService.listActiveOfficers());
	}
}
