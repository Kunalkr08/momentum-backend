package com.momentum.backend.vault;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface VaultItemRepository extends JpaRepository<VaultItem, UUID> {
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select item from VaultItem item where item.id = :id")
	Optional<VaultItem> findForUpdate(UUID id);

	List<VaultItem> findByUserIdAndSeqGreaterThanOrderBySeqAsc(UUID userId, long seq, Pageable page);

	@Query(value = "select nextval('vault_item_seq')", nativeQuery = true)
	long nextSeq();
}

interface VaultKeyRepository extends JpaRepository<VaultKey, UUID> {
}
