package com.claimsplatform.audit.application;

import com.claimsplatform.audit.domain.AuditAction;
import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.audit.domain.AuditLog;
import com.claimsplatform.audit.infrastructure.AuditLogRepository;
import com.claimsplatform.shared.security.CurrentUser;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Append-only audit writer running strictly inside the caller's database transaction (ADR-0012).
 */
@Service
public class AuditService {

	private final AuditLogRepository auditLogRepository;
	private final Clock clock;

	public AuditService(AuditLogRepository auditLogRepository, Clock clock) {
		this.auditLogRepository = auditLogRepository;
		this.clock = clock;
	}

	/**
	 * ADR-0012: appends an audit record within the caller's mandatory transaction using a {@link CurrentUser}.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public AuditLog record(
			AuditEntityType entityType,
			Long entityId,
			AuditAction action,
			CurrentUser actor,
			Map<String, Object> details
	) {
		Long actorId = actor != null ? actor.id() : null;
		String actorRole = actor != null ? actor.role().name() : "SYSTEM";
		return record(entityType, entityId, action, actorId, actorRole, details);
	}

	/**
	 * ADR-0012: appends an audit record within the caller's mandatory transaction using explicit actor fields.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public AuditLog record(
			AuditEntityType entityType,
			Long entityId,
			AuditAction action,
			Long actorId,
			String actorRole,
			Map<String, Object> details
	) {
		Objects.requireNonNull(entityType, "entityType must not be null");
		Objects.requireNonNull(entityId, "entityId must not be null");
		Objects.requireNonNull(action, "action must not be null");

		AuditLog entry = new AuditLog(
				entityType,
				entityId,
				action,
				actorId,
				actorRole,
				details,
				Instant.now(clock)
		);
		return auditLogRepository.save(entry);
	}

	/**
	 * Returns all audit entries for a claim in chronological order for timeline construction.
	 */
	@Transactional(readOnly = true)
	public List<AuditLog> findForClaim(Long claimId) {
		Objects.requireNonNull(claimId, "claimId must not be null");
		return auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtAscIdAsc(AuditEntityType.CLAIM, claimId);
	}

	/**
	 * Returns all audit entries for a given entity in chronological order.
	 */
	@Transactional(readOnly = true)
	public List<AuditLog> findForEntity(AuditEntityType entityType, Long entityId) {
		Objects.requireNonNull(entityType, "entityType must not be null");
		Objects.requireNonNull(entityId, "entityId must not be null");
		return auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtAscIdAsc(entityType, entityId);
	}
}
