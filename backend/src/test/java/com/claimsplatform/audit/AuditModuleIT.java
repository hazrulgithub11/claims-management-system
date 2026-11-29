package com.claimsplatform.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.claimsplatform.AbstractIntegrationTest;
import com.claimsplatform.audit.application.AuditService;
import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.audit.infrastructure.AuditLogRepository;
import com.claimsplatform.shared.security.CurrentUser;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import com.claimsplatform.users.infrastructure.UserRepository;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

class AuditModuleIT extends AbstractIntegrationTest {

	@Autowired
	private AuditService auditService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private TransactionTemplate transactionTemplate;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@AfterEach
	void cleanUp() {
		jdbcTemplate.execute("TRUNCATE TABLE audit_log, claims, users RESTART IDENTITY CASCADE");
	}

	@Test
	void recordsAuditEntryInsideTransactionWithJsonbDetailsAndChronologicalOrder() {
		User actor = userRepository.save(
				new User("Aisha Rahman", "aisha@example.test", "bcrypt-hash", UserRole.CLAIMANT, Instant.now())
		);
		CurrentUser currentUser = new CurrentUser(actor.getId(), actor.getEmail(), actor.getName(), actor.getRole());

		Long claimId = 42L;
		transactionTemplate.executeWithoutResult(status -> {
			auditService.record(
					AuditEntityType.CLAIM,
					claimId,
					AuditAction.CLAIM_SUBMITTED,
					currentUser,
					Map.of("toStatus", "PENDING_ASSIGNMENT", "claimType", "MOTOR", "estimatedLoss", "4500.00")
			);
			auditService.record(
					AuditEntityType.CLAIM,
					claimId,
					AuditAction.DOCUMENT_UPLOADED,
					actor.getId(),
					UserRole.CLAIMANT.name(),
					Map.of("documentId", 101, "fileName", "police-report.pdf")
			);
		});

		List<AuditLog> entries = auditService.findForClaim(claimId);
		assertThat(entries).hasSize(2);

		AuditLog first = entries.get(0);
		assertThat(first.getEntityType()).isEqualTo(AuditEntityType.CLAIM);
		assertThat(first.getEntityId()).isEqualTo(claimId);
		assertThat(first.getAction()).isEqualTo(AuditAction.CLAIM_SUBMITTED.name());
		assertThat(first.getActorId()).isEqualTo(actor.getId());
		assertThat(first.getActorRole()).isEqualTo("CLAIMANT");
		assertThat(first.getCreatedAt()).isNotNull();
		assertThat(first.getDetails())
				.containsEntry("toStatus", "PENDING_ASSIGNMENT")
				.containsEntry("claimType", "MOTOR")
				.containsEntry("estimatedLoss", "4500.00");

		AuditLog second = entries.get(1);
		assertThat(second.getAction()).isEqualTo(AuditAction.DOCUMENT_UPLOADED.name());
		assertThat(second.getDetails())
				.containsEntry("documentId", 101)
				.containsEntry("fileName", "police-report.pdf");
		assertThat(second.getCreatedAt()).isAfterOrEqualTo(first.getCreatedAt());
	}

	@Test
	void auditRowRollsBackWhenEnclosingTransactionThrowsRuntimeException() {
		User actor = userRepository.save(
				new User("Officer One", "officer1@example.test", "bcrypt-hash", UserRole.OFFICER, Instant.now())
		);

		assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
			auditService.record(
					AuditEntityType.CLAIM,
					777L,
					AuditAction.CLAIM_ASSIGNED,
					actor.getId(),
					UserRole.OFFICER.name(),
					Map.of("fromStatus", "PENDING_ASSIGNMENT", "toStatus", "UNDER_REVIEW", "officerId", actor.getId())
			);
			throw new IllegalStateException("Simulated downstream failure forcing rollback");
		})).isInstanceOf(IllegalStateException.class);

		assertThat(auditService.findForClaim(777L)).isEmpty();
	}

	@Test
	void rejectsAuditWriteOutsideExistingTransaction() {
		assertThatThrownBy(() -> auditService.record(
				AuditEntityType.USER,
				1L,
				AuditAction.USER_REGISTERED,
				null,
				"SYSTEM",
				Map.of("email", "orphan@example.test")
		)).isInstanceOf(IllegalTransactionStateException.class);
	}

	@Test
	void auditRepositoryExposesOnlyAppendAndReadMethods() {
		List<String> methodNames = Arrays.stream(AuditLogRepository.class.getMethods())
				.map(Method::getName)
				.toList();

		assertThat(methodNames)
				.contains("save")
				.noneMatch(name -> name.startsWith("delete") || name.startsWith("remove") || name.startsWith("update"));
	}
}
