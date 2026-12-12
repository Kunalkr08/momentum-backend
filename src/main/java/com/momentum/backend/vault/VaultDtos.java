package com.momentum.backend.vault;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class VaultDtos {
	private VaultDtos() {
	}

	/** One change from the phone. {@code updatedAt} is the last-write-wins clock. */
	public record ItemChange(
			@NotNull UUID id,
			@Size(max = 16_384) String ciphertext,
			@Size(max = 32) String nonce,
			@Min(1) Integer keyVersion,
			@NotNull Instant updatedAt,
			boolean deleted) {
	}

	public record SyncRequest(
			@Min(0) long cursor,
			@Valid @NotNull @Size(max = 100) List<ItemChange> changes,
			@Min(1) @Max(200) Integer pageSize) {
	}

	public enum ResultStatus {
		/** Stored (or already stored by an earlier retry of the same change). */
		APPLIED,
		/** The server already had a newer version; the phone will receive it in {@code changes}. */
		STALE,
		REJECTED
	}

	public record ItemResult(UUID id, ResultStatus status, String code) {
	}

	public record Item(
			UUID id, String ciphertext, String nonce, int keyVersion,
			Instant updatedAt, boolean deleted, long cursor) {
	}

	public record SyncResponse(List<ItemResult> results, List<Item> changes, long nextCursor, boolean hasMore) {
	}

	public record KeyRequest(
			@NotBlank @Size(max = 256) String wrappedKey,
			@NotBlank @Size(max = 32) String nonce,
			@NotBlank @Size(max = 64) String salt,
			@NotBlank @Size(max = 32) String kdf,
			@Min(1) int iterations,
			@Min(1) int keyVersion) {
	}

	public record KeyResponse(
			String wrappedKey, String nonce, String salt, String kdf,
			int iterations, int keyVersion, Instant updatedAt) {
	}
}
