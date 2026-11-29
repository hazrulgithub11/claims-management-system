package com.claimsplatform.audit.infrastructure;

import com.claimsplatform.audit.domain.AuditEntityType;
import com.claimsplatform.audit.domain.AuditLog;
import java.util.List;
import org.springframework.data.repository.Repository;

/**
 * Append-only repository for {@link AuditLog}. Intentionally extends {@link Repository}
 * rather than {@code JpaRepository} so no update or delete methods are exposed (ADR-0012).
 */
public interface AuditLogRepository extends Repository<AuditLog, Long> {

	AuditLog save(AuditLog auditLog);

	List<AuditLog> findByEntityTypeAndEntityIdOrderByCreatedAtAscIdAsc(
			AuditEntityType entityType,
			Long entityId
	);

	List<AuditLog> findByEntityTypeAndEntityIdAndActionOrderByCreatedAtAscIdAsc(
			AuditEntityType entityType,
			Long entityId,
			String action
	);
}
