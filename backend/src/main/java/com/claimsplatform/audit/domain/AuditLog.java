package com.claimsplatform.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "audit_log")
public class AuditLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "entity_type", nullable = false, length = 30, updatable = false)
	private AuditEntityType entityType;

	@Column(name = "entity_id", nullable = false, updatable = false)
	private Long entityId;

	@Column(name = "action", nullable = false, length = 50, updatable = false)
	private String action;

	@Column(name = "actor_id", updatable = false)
	private Long actorId;

	@Column(name = "actor_role", length = 20, updatable = false)
	private String actorRole;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "details", nullable = false, columnDefinition = "jsonb", updatable = false)
	private Map<String, Object> details;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected AuditLog() {
	}

	public AuditLog(
			AuditEntityType entityType,
			Long entityId,
			AuditAction action,
			Long actorId,
			String actorRole,
			Map<String, Object> details,
			Instant createdAt
	) {
		this(
				entityType,
				entityId,
				Objects.requireNonNull(action, "action must not be null").name(),
				actorId,
				actorRole,
				details,
				createdAt
		);
	}

	public AuditLog(
			AuditEntityType entityType,
			Long entityId,
			String action,
			Long actorId,
			String actorRole,
			Map<String, Object> details,
			Instant createdAt
	) {
		this.entityType = Objects.requireNonNull(entityType, "entityType must not be null");
		this.entityId = Objects.requireNonNull(entityId, "entityId must not be null");
		this.action = Objects.requireNonNull(action, "action must not be null");
		this.actorId = actorId;
		this.actorRole = actorRole;
		this.details = details == null ? new LinkedHashMap<>() : new LinkedHashMap<>(details);
		this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
	}

	public Long getId() {
		return id;
	}

	public AuditEntityType getEntityType() {
		return entityType;
	}

	public Long getEntityId() {
		return entityId;
	}

	public String getAction() {
		return action;
	}

	public Long getActorId() {
		return actorId;
	}

	public String getActorRole() {
		return actorRole;
	}

	public Map<String, Object> getDetails() {
		return details == null ? Map.of() : Collections.unmodifiableMap(details);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
