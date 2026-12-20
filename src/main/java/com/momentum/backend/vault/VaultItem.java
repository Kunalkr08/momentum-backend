package com.momentum.backend.vault;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One saved login, as an encrypted blob. The server cannot read its contents. */
@Entity
@Table(name = "vault_item")
public class VaultItem {
	@Id
	@Column(nullable = false, updatable = false)
	private UUID id;
	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;
	@Column(nullable = false, columnDefinition = "text")
	private String ciphertext;
	@Column(nullable = false, length = 32)
	private String nonce;
	@Column(name = "key_version", nullable = false)
	private int keyVersion;
	@Column(name = "client_updated_at", nullable = false)
	private Instant clientUpdatedAt;
	@Column(nullable = false)
	private boolean deleted;
	@Column(nullable = false)
	private long seq;
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected VaultItem() {
	}

	public VaultItem(UUID id, UUID userId, Instant now) {
		this.id = id;
		this.userId = userId;
		this.createdAt = now;
	}

	/** Takes the client's version of the item. Tombstones keep no encrypted data. */
	public void apply(VaultDtos.ItemChange change, long seq, Instant now) {
		this.deleted = change.deleted();
		this.ciphertext = change.deleted() ? "" : change.ciphertext();
		this.nonce = change.deleted() ? "" : change.nonce();
		this.keyVersion = change.keyVersion() == null ? 1 : change.keyVersion();
		this.clientUpdatedAt = change.updatedAt();
		this.seq = seq;
		this.updatedAt = now;
	}

	public UUID getId() { return id; }
	public UUID getUserId() { return userId; }
	public String getCiphertext() { return ciphertext; }
	public String getNonce() { return nonce; }
	public int getKeyVersion() { return keyVersion; }
	public Instant getClientUpdatedAt() { return clientUpdatedAt; }
	public boolean isDeleted() { return deleted; }
	public long getSeq() { return seq; }
}
