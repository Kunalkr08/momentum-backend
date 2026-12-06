package com.momentum.backend.sync;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.momentum.backend.common.ApiException;

@Service
public class SyncService {
	private final SyncMutationProcessor processor;
	private final SyncChangeRepository changes;
	private final ObjectMapper objectMapper;

	public SyncService(SyncMutationProcessor processor, SyncChangeRepository changes, ObjectMapper objectMapper) {
		this.processor = processor;
		this.changes = changes;
		this.objectMapper = objectMapper;
	}

	@Transactional(readOnly = true)
	public SyncDtos.SyncResponse synchronize(UUID userId, SyncDtos.SyncRequest request) {
		long cursor = request.cursor() == null ? 0 : request.cursor();
		int pageSize = request.pageSize() == null ? 100 : request.pageSize();
		List<SyncDtos.UploadResult> uploadResults = request.changes().stream()
				.map(mutation -> apply(userId, mutation))
				.toList();

		List<SyncChange> fetched = changes.findAllByUserIdAndSequenceIdGreaterThanOrderBySequenceIdAsc(
				userId, cursor, PageRequest.of(0, pageSize + 1));
		boolean hasMore = fetched.size() > pageSize;
		List<SyncChange> page = hasMore ? fetched.subList(0, pageSize) : fetched;
		List<SyncDtos.RemoteChange> remote = page.stream().map(change -> new SyncDtos.RemoteChange(
				change.getSequenceId(), change.getEntityType(), change.getEntityId(),
				change.getOperation(), change.getEntityVersion(), change.getUpdatedAt(), change.getPayload()))
				.toList();
		long nextCursor = page.isEmpty() ? cursor : page.getLast().getSequenceId();
		return new SyncDtos.SyncResponse(uploadResults, remote, nextCursor, hasMore, java.time.Instant.now());
	}

	private SyncDtos.UploadResult apply(UUID userId, SyncDtos.MutationRequest mutation) {
		String hash = requestHash(mutation);
		try {
			return processor.apply(userId, mutation, hash);
		} catch (ApiException failure) {
			return processor.reject(userId, mutation, hash, failure);
		} catch (DataIntegrityViolationException failure) {
			return processor.reject(userId, mutation, hash,
					com.momentum.backend.common.ApiException.conflict(
							"DATA_CONFLICT", "The change conflicts with an existing record"));
		}
	}

	private String requestHash(SyncDtos.MutationRequest mutation) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(objectMapper.writeValueAsBytes(mutation));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is required by the Java runtime", exception);
		} catch (JacksonException exception) {
			throw new IllegalStateException("Could not serialize sync mutation", exception);
		}
	}
}
