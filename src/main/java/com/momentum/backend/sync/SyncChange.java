package com.momentum.backend.sync;

import java.time.Instant;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sync_change")
public class SyncChange {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "sequence_id")
	private Long sequenceId;
	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;
	@Enumerated(EnumType.STRING)
	@Column(name = "entity_type", nullable = false, length = 32)
	private SyncDtos.EntityType entityType;
	@Column(name = "entity_id", nullable = false)
	private UUID entityId;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private SyncDtos.Operation operation;
	@Column(name = "entity_version", nullable = false)
	private long entityVersion;
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private JsonNode payload;

	protected SyncChange() {
	}

	public SyncChange(UUID userId, SyncDtos.EntityType entityType, UUID entityId,
			SyncDtos.Operation operation, long entityVersion, Instant updatedAt, JsonNode payload) {
		this.userId = userId;
		this.entityType = entityType;
		this.entityId = entityId;
		this.operation = operation;
		this.entityVersion = entityVersion;
		this.updatedAt = updatedAt;
		this.payload = payload;
	}

	public long getSequenceId() { return sequenceId; }
	public SyncDtos.EntityType getEntityType() { return entityType; }
	public UUID getEntityId() { return entityId; }
	public SyncDtos.Operation getOperation() { return operation; }
	public long getEntityVersion() { return entityVersion; }
	public Instant getUpdatedAt() { return updatedAt; }
	public JsonNode getPayload() { return payload; }
}
