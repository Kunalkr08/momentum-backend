package com.momentum.backend.sync;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SyncChangeRecorder {
	private final SyncChangeRepository changes;
	private final ObjectMapper objectMapper;

	public SyncChangeRecorder(SyncChangeRepository changes, ObjectMapper objectMapper) {
		this.changes = changes;
		this.objectMapper = objectMapper;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void record(UUID userId, SyncDtos.EntityType type, UUID id, long version, Object payload) {
		JsonNode snapshot = objectMapper.valueToTree(payload);
		changes.save(new SyncChange(userId, type, id, SyncDtos.Operation.UPSERT, version, Instant.now(), snapshot));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void recordDelete(UUID userId, SyncDtos.EntityType type, UUID id, long version) {
		Instant deletedAt = Instant.now();
		JsonNode tombstone = objectMapper.valueToTree(Map.of(
				"id", id.toString(),
				"deletedAt", deletedAt.toString(),
				"version", version));
		changes.save(new SyncChange(userId, type, id, SyncDtos.Operation.DELETE, version, deletedAt, tombstone));
	}
}
