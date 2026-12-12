package com.momentum.backend.vault;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The user's vault key, wrapped on the phone with a key derived from their vault password.
 * Without that password this blob is useless, so the server cannot decrypt vault items.
 */
@Entity
@Table(name = "vault_key")
public class VaultKey {
	@Id
	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;
	@Column(name = "wrapped_key", nullable = false, columnDefinition = "text")
	private String wrappedKey;
	@Column(nullable = false, length = 32)
	private String nonce;
	@Column(nullable = false, length = 64)
	private String salt;
	@Column(nullable = false, length = 32)
	private String kdf;
	@Column(nullable = false)
	private int iterations;
	@Column(name = "key_version", nullable = false)
	private int keyVersion;
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected VaultKey() {
	}

	public VaultKey(UUID userId, Instant now) {
		this.userId = userId;
		this.createdAt = now;
	}

	public void update(VaultDtos.KeyRequest request, Instant now) {
		this.wrappedKey = request.wrappedKey();
		this.nonce = request.nonce();
		this.salt = request.salt();
		this.kdf = request.kdf();
		this.iterations = request.iterations();
		this.keyVersion = request.keyVersion();
		this.updatedAt = now;
	}

	public UUID getUserId() { return userId; }
	public String getWrappedKey() { return wrappedKey; }
	public String getNonce() { return nonce; }
	public String getSalt() { return salt; }
	public String getKdf() { return kdf; }
	public int getIterations() { return iterations; }
	public int getKeyVersion() { return keyVersion; }
	public Instant getUpdatedAt() { return updatedAt; }
}
