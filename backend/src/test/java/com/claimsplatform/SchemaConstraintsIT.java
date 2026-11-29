package com.claimsplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.claims.domain.Claim;
import com.claimsplatform.claims.domain.ClaimType;
import com.claimsplatform.users.domain.User;
import com.claimsplatform.users.domain.UserRole;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class SchemaConstraintsIT extends AbstractIntegrationTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private TransactionTemplate transactionTemplate;

	@AfterEach
	void cleanUp() {
		jdbcTemplate.execute(
				"TRUNCATE TABLE audit_log, claim_decisions, claim_documents, "
						+ "claim_information_requests, claim_assignments, claims, users RESTART IDENTITY CASCADE"
		);
	}

	@Test
	void flywayMigrationCreatesAllTablesAndSequence() {
		List<String> tables = jdbcTemplate.queryForList(
				"SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
				String.class
		);
		assertThat(tables).contains(
				"users",
				"claims",
				"claim_assignments",
				"claim_information_requests",
				"claim_documents",
				"claim_decisions",
				"audit_log"
		);

		Long nextRef = jdbcTemplate.queryForObject("SELECT nextval('claim_reference_seq')", Long.class);
		assertThat(nextRef).isNotNull().isPositive();
	}

	@Test
	void secondActiveAssignmentForSameClaimViolatesPartialUniqueIndex() {
		Long claimantId = insertUser("Claimant One", "claimant1@example.test", "CLAIMANT");
		Long officer1Id = insertUser("Officer One", "officer1@example.test", "OFFICER");
		Long officer2Id = insertUser("Officer Two", "officer2@example.test", "OFFICER");
		Long claimId = insertClaim("CLM-2026-000001", claimantId, "UNDER_REVIEW", officer1Id);

		jdbcTemplate.update(
				"INSERT INTO claim_assignments (claim_id, officer_id, assigned_by, assignment_status) VALUES (?, ?, ?, 'RELEASED')",
				claimId, officer2Id, officer2Id
		);
		jdbcTemplate.update(
				"INSERT INTO claim_assignments (claim_id, officer_id, assigned_by, assignment_status) VALUES (?, ?, ?, 'ACTIVE')",
				claimId, officer1Id, officer1Id
		);

		assertThatThrownBy(() -> jdbcTemplate.update(
				"INSERT INTO claim_assignments (claim_id, officer_id, assigned_by, assignment_status) VALUES (?, ?, ?, 'ACTIVE')",
				claimId, officer2Id, officer2Id
		)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void secondOpenInformationRequestForSameClaimViolatesPartialUniqueIndex() {
		Long claimantId = insertUser("Claimant Info", "claimant-info@example.test", "CLAIMANT");
		Long officerId = insertUser("Officer Info", "officer-info@example.test", "OFFICER");
		Long claimId = insertClaim("CLM-2026-000002", claimantId, "INFORMATION_REQUESTED", officerId);

		jdbcTemplate.update(
				"INSERT INTO claim_information_requests (claim_id, requested_by, request_message, status) VALUES (?, ?, ?, 'RESPONDED')",
				claimId, officerId, "First answered question"
		);
		jdbcTemplate.update(
				"INSERT INTO claim_information_requests (claim_id, requested_by, request_message, status) VALUES (?, ?, ?, 'OPEN')",
				claimId, officerId, "Please provide police report"
		);

		assertThatThrownBy(() -> jdbcTemplate.update(
				"INSERT INTO claim_information_requests (claim_id, requested_by, request_message, status) VALUES (?, ?, ?, 'OPEN')",
				claimId, officerId, "Second concurrent open question"
		)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void checkConstraintsEnforceStatusOfficerPresenceAndApprovedSettlementAmount() {
		Long claimantId = insertUser("Claimant Check", "claimant-check@example.test", "CLAIMANT");
		Long officerId = insertUser("Officer Check", "officer-check@example.test", "OFFICER");

		assertThatThrownBy(() -> insertClaim("CLM-2026-000003", claimantId, "PENDING_ASSIGNMENT", officerId))
				.isInstanceOf(DataIntegrityViolationException.class);

		assertThatThrownBy(() -> insertClaim("CLM-2026-000004", claimantId, "UNDER_REVIEW", null))
				.isInstanceOf(DataIntegrityViolationException.class);

		Long claimId = insertClaim("CLM-2026-000005", claimantId, "UNDER_REVIEW", officerId);

		assertThatThrownBy(() -> jdbcTemplate.update(
				"INSERT INTO claim_decisions (claim_id, decision, decision_reason, settlement_amount, decided_by, decided_by_role) "
						+ "VALUES (?, 'APPROVED', 'Missing amount', NULL, ?, 'OFFICER')",
				claimId, officerId
		)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void jpaEntitiesPersistAndRoundTripCurrencyAndJsonbCleanly() {
		Instant now = Instant.parse("2026-11-29T09:00:00Z");

		Long auditId = transactionTemplate.execute(status -> {
			User claimant = new User("Aisha Rahman", "aisha@example.test", "hashed-pw", UserRole.CLAIMANT, now);
			entityManager.persist(claimant);
			entityManager.flush();

			Claim claim = new Claim(
					"CLM-2026-000099",
					claimant.getId(),
					ClaimType.MOTOR,
					"XA",
					"USD",
					LocalDate.of(2026, 11, 20),
					"Rear-ended at traffic lights.",
					new BigDecimal("4500.00"),
					now
			);
			entityManager.persist(claim);
			entityManager.flush();

			AuditLog audit = new AuditLog(
					AuditEntityType.CLAIM,
					claim.getId(),
					"CLAIM_SUBMITTED",
					claimant.getId(),
					UserRole.CLAIMANT.name(),
					Map.of("toStatus", "PENDING_ASSIGNMENT", "claimType", "MOTOR"),
					now
			);
			entityManager.persist(audit);
			entityManager.flush();
			return audit.getId();
		});

		transactionTemplate.executeWithoutResult(status -> {
			AuditLog loaded = entityManager.find(AuditLog.class, auditId);
			assertThat(loaded).isNotNull();
			assertThat(loaded.getDetails())
					.containsEntry("toStatus", "PENDING_ASSIGNMENT")
					.containsEntry("claimType", "MOTOR");

			Claim loadedClaim = entityManager.find(Claim.class, loaded.getEntityId());
			assertThat(loadedClaim).isNotNull();
			assertThat(loadedClaim.getCurrency()).isEqualTo("USD");
			assertThat(loadedClaim.getEstimatedLoss()).isEqualByComparingTo("4500.00");
		});
	}

	private Long insertUser(String name, String email, String role) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO users (name, email, password_hash, role) VALUES (?, ?, ?, ?) RETURNING id",
				Long.class,
				name, email, "placeholder-hash", role
		);
	}

	private Long insertClaim(String reference, Long claimantId, String status, Long officerId) {
		return jdbcTemplate.queryForObject(
				"INSERT INTO claims (claim_reference, claimant_id, claim_type, market, currency, status, "
						+ "incident_date, incident_description, estimated_loss, current_officer_id) "
						+ "VALUES (?, ?, 'MOTOR', 'XA', 'USD', ?, DATE '2026-11-20', 'Incident description text', 1000.00, ?) "
						+ "RETURNING id",
				Long.class,
				reference, claimantId, status, officerId
		);
	}
}
