package com.claimsplatform.claims.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.claims.api.dto.TimelineEventResponse;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ClaimTimelineMapperTest {

	private final ClaimTimelineMapper mapper = new ClaimTimelineMapper();

	private static final Instant AT = Instant.parse("2026-11-29T10:00:00Z");
	private static final CurrentUser CLAIMANT_VIEWER = new CurrentUser(1L, "aisha@example.test", "Aisha Rahman", UserRole.CLAIMANT);
	private static final CurrentUser MANAGER_VIEWER = new CurrentUser(3L, "mgr@example.test", "Manager One", UserRole.MANAGER);

	@Test
	void claimantMaskingHidesReassignedStripsInternalReasonsAndMasksStaffNames() {
		User officerA = new User("Officer Alpha", "alpha@example.test", "hash", UserRole.OFFICER, AT);
		User officerB = new User("Officer Beta", "beta@example.test", "hash", UserRole.OFFICER, AT);
		User manager = new User("Manager One", "mgr@example.test", "hash", UserRole.MANAGER, AT);
		Map<Long, User> users = Map.of(2L, officerA, 4L, officerB, 3L, manager);

		// CLAIM_REASSIGNED -> completely hidden from claimants, visible to staff with target officer name
		AuditLog reassigned = new AuditLog(
				AuditEntityType.CLAIM,
				10L,
				AuditAction.CLAIM_REASSIGNED,
				3L,
				"MANAGER",
				Map.of("fromOfficerId", 2L, "toOfficerId", 4L, "reason", "Internal workload rebalance"),
				AT
		);
		assertThat(mapper.toEvent(reassigned, "USD", CLAIMANT_VIEWER, users)).isNull();

		TimelineEventResponse staffReassigned = mapper.toEvent(reassigned, "USD", MANAGER_VIEWER, users);
		assertThat(staffReassigned).isNotNull();
		assertThat(staffReassigned.actor().id()).isEqualTo(3L);
		assertThat(staffReassigned.actor().name()).isEqualTo("Manager One");
		assertThat(staffReassigned.summary()).isEqualTo("Claim reassigned to Officer Beta");
		assertThat(staffReassigned.details())
				.containsEntry("fromOfficerId", 2L)
				.containsEntry("toOfficerId", 4L)
				.containsEntry("reason", "Internal workload rebalance");

		// CLAIM_RELEASED -> claimant sees generic waiting summary with masked actor and NO reason or officerId
		AuditLog released = new AuditLog(
				AuditEntityType.CLAIM,
				10L,
				AuditAction.CLAIM_RELEASED,
				2L,
				"OFFICER",
				Map.of("fromStatus", "UNDER_REVIEW", "toStatus", "PENDING_ASSIGNMENT", "officerId", 2L, "reason", "Secret leave note"),
				AT
		);
		TimelineEventResponse claimantReleased = mapper.toEvent(released, "USD", CLAIMANT_VIEWER, users);
		assertThat(claimantReleased).isNotNull();
		assertThat(claimantReleased.actor().id()).isNull();
		assertThat(claimantReleased.actor().name()).isEqualTo("Claims officer");
		assertThat(claimantReleased.actor().role()).isEqualTo("OFFICER");
		assertThat(claimantReleased.summary()).isEqualTo("Your claim is waiting for an officer");
		assertThat(claimantReleased.details())
				.containsEntry("fromStatus", "UNDER_REVIEW")
				.containsEntry("toStatus", "PENDING_ASSIGNMENT")
				.doesNotContainKeys("reason", "officerId");

		// CLAIM_ASSIGNED -> claimant sees standard summary, masked actor, no officerId
		AuditLog assigned = new AuditLog(
				AuditEntityType.CLAIM,
				10L,
				AuditAction.CLAIM_ASSIGNED,
				2L,
				"OFFICER",
				Map.of("fromStatus", "PENDING_ASSIGNMENT", "toStatus", "UNDER_REVIEW", "officerId", 2L),
				AT
		);
		TimelineEventResponse claimantAssigned = mapper.toEvent(assigned, "USD", CLAIMANT_VIEWER, users);
		assertThat(claimantAssigned).isNotNull();
		assertThat(claimantAssigned.actor().id()).isNull();
		assertThat(claimantAssigned.actor().name()).isEqualTo("Claims officer");
		assertThat(claimantAssigned.summary()).isEqualTo("A claims officer started reviewing your claim");
		assertThat(claimantAssigned.details())
				.containsEntry("toStatus", "UNDER_REVIEW")
				.doesNotContainKey("officerId");
	}

	@Test
	void claimantSeesDecisionDetailsAndInfoRequestsWhileManagerOverrideFlagsRemainStaffOnly() {
		User manager = new User("Manager One", "mgr@example.test", "hash", UserRole.MANAGER, AT);
		Map<Long, User> users = Map.of(3L, manager);

		Map<String, Object> approveDetails = new LinkedHashMap<>();
		approveDetails.put("fromStatus", "INFORMATION_REQUESTED");
		approveDetails.put("toStatus", "APPROVED");
		approveDetails.put("settlementAmount", "1800.00");
		approveDetails.put("decidedByRole", "MANAGER");
		approveDetails.put("note", "Approved based on verified invoices.");
		approveDetails.put("closedRequestId", 77L);
		approveDetails.put("closedByDecision", true);
		approveDetails.put("override", true);

		AuditLog approved = new AuditLog(
				AuditEntityType.CLAIM,
				10L,
				AuditAction.CLAIM_APPROVED,
				3L,
				"MANAGER",
				approveDetails,
				AT
		);

		TimelineEventResponse claimantApproved = mapper.toEvent(approved, "USD", CLAIMANT_VIEWER, users);
		assertThat(claimantApproved).isNotNull();
		assertThat(claimantApproved.actor().id()).isNull();
		assertThat(claimantApproved.actor().name()).isEqualTo("Claims officer");
		assertThat(claimantApproved.summary()).isEqualTo("Claim approved for USD 1800.00");
		assertThat(claimantApproved.details())
				.containsEntry("settlementAmount", "1800.00")
				.containsEntry("note", "Approved based on verified invoices.")
				.doesNotContainKeys("override", "closedRequestId", "closedByDecision", "decidedByRole");

		TimelineEventResponse staffApproved = mapper.toEvent(approved, "USD", MANAGER_VIEWER, users);
		assertThat(staffApproved).isNotNull();
		assertThat(staffApproved.actor().id()).isEqualTo(3L);
		assertThat(staffApproved.actor().name()).isEqualTo("Manager One");
		assertThat(staffApproved.summary()).isEqualTo("Claim approved for USD 1800.00 (manager override)");
		assertThat(staffApproved.details())
				.containsEntry("override", true)
				.containsEntry("closedRequestId", 77L)
				.containsEntry("decidedByRole", "MANAGER");
	}
}
