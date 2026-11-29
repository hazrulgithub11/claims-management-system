package com.claimsplatform.assignments.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.claimsplatform.assignments.api.dto.ReleaseClaimRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ClaimAssignmentTest {

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void assignmentTransitionsUpdateStatusReasonAndTimestamp() {
		Instant assignedAt = Instant.parse("2026-11-29T10:00:00Z");
		Instant endedAt = Instant.parse("2026-11-29T12:00:00Z");

		ClaimAssignment released = new ClaimAssignment(1L, 10L, 10L, assignedAt);
		assertThat(released.getAssignmentStatus()).isEqualTo(AssignmentStatus.ACTIVE);
		released.markReleased("Conflict of interest.", endedAt);
		assertThat(released.getAssignmentStatus()).isEqualTo(AssignmentStatus.RELEASED);
		assertThat(released.getReleaseReason()).isEqualTo("Conflict of interest.");
		assertThat(released.getReleasedAt()).isEqualTo(endedAt);

		ClaimAssignment reassigned = new ClaimAssignment(1L, 10L, 10L, assignedAt);
		reassigned.markReassigned("Workload balancing.", endedAt);
		assertThat(reassigned.getAssignmentStatus()).isEqualTo(AssignmentStatus.REASSIGNED);
		assertThat(reassigned.getReleaseReason()).isEqualTo("Workload balancing.");
		assertThat(reassigned.getReleasedAt()).isEqualTo(endedAt);

		ClaimAssignment completed = new ClaimAssignment(1L, 10L, 10L, assignedAt);
		completed.markCompleted(endedAt);
		assertThat(completed.getAssignmentStatus()).isEqualTo(AssignmentStatus.COMPLETED);
		assertThat(completed.getReleasedAt()).isEqualTo(endedAt);
	}

	@Test
	void releaseReasonRequiresFiveToOneThousandTrimmedCharacters() {
		assertThat(validator.validate(new ReleaseClaimRequest("  Valid reason  "))).isEmpty();
		assertThat(validator.validate(new ReleaseClaimRequest("   "))).isNotEmpty();
		assertThat(validator.validate(new ReleaseClaimRequest("  abcd  "))).isNotEmpty();
		assertThat(validator.validate(new ReleaseClaimRequest("a".repeat(1001)))).isNotEmpty();
	}
}
