package com.momentum.backend.sync;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "sync_mutation_receipt", uniqueConstraints = @UniqueConstraint(
		name = "uq_sync_mutation_user_id", columnNames = { "user_id", "mutation_id" }))
public class SyncMutationReceipt {
	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;
	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;
	@Column(name = "mutation_id", nullable = false, updatable = false)
	private UUID mutationId;
	@Column(name = "request_hash", nullable = false, length = 64)
	private String requestHash;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private SyncDtos.UploadStatus status;
	@Column(name = "entity_type", nullable = false, length = 32)
	private String entityType;
	@Column(name = "entity_id", nullable = false)
	private UUID entityId;
	@Column(name = "server_version")
	private Long serverVersion;
	@Column(length = 64)
	private String code;
	@Column(length = 500)
	private String message;
	@Column(name = "processed_at", nullable = false)
	private Instant processedAt;

	protected SyncMutationReceipt() {
	}

	public SyncMutationReceipt(UUID userId, SyncDtos.MutationRequest mutation, String requestHash,
			SyncDtos.UploadStatus status, Long serverVersion, String code, String message) {
		this.userId = userId;
		this.mutationId = mutation.mutationId();
		this.requestHash = requestHash;
		this.status = status;
		this.entityType = mutation.entityType().name();
		this.entityId = mutation.entityId();
		this.serverVersion = serverVersion;
		this.code = code;
		this.message = message;
		this.processedAt = Instant.now();
	}

	public UUID getMutationId() { return mutationId; }
	public String getRequestHash() { return requestHash; }
	public SyncDtos.UploadStatus getStatus() { return status; }
	public Long getServerVersion() { return serverVersion; }
	public String getCode() { return code; }
	public String getMessage() { return message; }
}
