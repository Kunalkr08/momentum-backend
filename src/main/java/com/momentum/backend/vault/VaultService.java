package com.momentum.backend.vault;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.momentum.backend.common.ApiException;

@Service
public class VaultService {
	static final String KDF_PBKDF2 = "PBKDF2-HMAC-SHA256";
	static final int MIN_PBKDF2_ITERATIONS = 600_000;
	private static final Duration MAX_CLOCK_SKEW = Duration.ofDays(1);
	private static final int DEFAULT_PAGE = 200;

	private final VaultItemRepository items;
	private final VaultKeyRepository keys;
	private final Clock clock;

	@Autowired
	public VaultService(VaultItemRepository items, VaultKeyRepository keys) {
		this(items, keys, Clock.systemUTC());
	}

	VaultService(VaultItemRepository items, VaultKeyRepository keys, Clock clock) {
		this.items = items;
		this.keys = keys;
		this.clock = clock;
	}

	/** Applies the phone's changes (last write wins), then returns everything newer than its cursor. */
	@Transactional
	public VaultDtos.SyncResponse sync(UUID userId, VaultDtos.SyncRequest request) {
		List<VaultDtos.ItemResult> results = new ArrayList<>();
		for (VaultDtos.ItemChange change : request.changes()) {
			results.add(apply(userId, change));
		}
		int pageSize = request.pageSize() == null ? DEFAULT_PAGE : request.pageSize();
		List<VaultItem> page = items.findByUserIdAndSeqGreaterThanOrderBySeqAsc(
				userId, request.cursor(), PageRequest.of(0, pageSize + 1));
		boolean hasMore = page.size() > pageSize;
		List<VaultItem> shown = hasMore ? page.subList(0, pageSize) : page;
		long nextCursor = shown.isEmpty() ? request.cursor() : shown.get(shown.size() - 1).getSeq();
		return new VaultDtos.SyncResponse(results, shown.stream().map(VaultService::item).toList(), nextCursor, hasMore);
	}

	private VaultDtos.ItemResult apply(UUID userId, VaultDtos.ItemChange change) {
		String problem = validate(change);
		if (problem != null) return new VaultDtos.ItemResult(change.id(), VaultDtos.ResultStatus.REJECTED, problem);

		Instant now = clock.instant();
		VaultItem existing = items.findForUpdate(change.id()).orElse(null);
		if (existing != null && !existing.getUserId().equals(userId)) {
			return new VaultDtos.ItemResult(change.id(), VaultDtos.ResultStatus.REJECTED, "ID_IN_USE");
		}
		if (existing != null) {
			int order = change.updatedAt().compareTo(existing.getClientUpdatedAt());
			if (order < 0) return new VaultDtos.ItemResult(change.id(), VaultDtos.ResultStatus.STALE, null);
			if (order == 0) {
				// A retry of a change the server already has is fine; a different change
				// with the same timestamp loses, so every phone ends up with the same copy.
				boolean same = existing.isDeleted() == change.deleted()
						&& (change.deleted() || Objects.equals(existing.getCiphertext(), change.ciphertext()));
				return new VaultDtos.ItemResult(change.id(),
						same ? VaultDtos.ResultStatus.APPLIED : VaultDtos.ResultStatus.STALE, null);
			}
		}
		VaultItem item = existing == null ? new VaultItem(change.id(), userId, now) : existing;
		item.apply(change, items.nextSeq(), now);
		items.save(item);
		return new VaultDtos.ItemResult(change.id(), VaultDtos.ResultStatus.APPLIED, null);
	}

	private String validate(VaultDtos.ItemChange change) {
		if (change.updatedAt().isAfter(clock.instant().plus(MAX_CLOCK_SKEW))) return "CLOCK_IN_FUTURE";
		if (change.deleted()) return null;
		if (change.ciphertext() == null || change.ciphertext().isBlank()) return "MISSING_CIPHERTEXT";
		if (change.nonce() == null || change.nonce().isBlank()) return "MISSING_NONCE";
		if (change.keyVersion() == null) return "MISSING_KEY_VERSION";
		return null;
	}

	@Transactional(readOnly = true)
	public VaultDtos.KeyResponse getKey(UUID userId) {
		return keys.findById(userId).map(VaultService::key).orElseThrow(() -> ApiException.notFound("Vault key"));
	}

	@Transactional
	public VaultDtos.KeyResponse saveKey(UUID userId, VaultDtos.KeyRequest request) {
		if (!KDF_PBKDF2.equals(request.kdf())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_KDF", "Use " + KDF_PBKDF2);
		}
		if (request.iterations() < MIN_PBKDF2_ITERATIONS) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_KDF",
					"Use at least " + MIN_PBKDF2_ITERATIONS + " iterations");
		}
		Instant now = clock.instant();
		VaultKey key = keys.findById(userId).orElseGet(() -> new VaultKey(userId, now));
		key.update(request, now);
		return key(keys.save(key));
	}

	private static VaultDtos.Item item(VaultItem item) {
		return new VaultDtos.Item(item.getId(), item.getCiphertext(), item.getNonce(), item.getKeyVersion(),
				item.getClientUpdatedAt(), item.isDeleted(), item.getSeq());
	}

	private static VaultDtos.KeyResponse key(VaultKey key) {
		return new VaultDtos.KeyResponse(key.getWrappedKey(), key.getNonce(), key.getSalt(), key.getKdf(),
				key.getIterations(), key.getKeyVersion(), key.getUpdatedAt());
	}
}
