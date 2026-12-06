package com.momentum.backend.sync;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyncMutationReceiptRepository extends JpaRepository<SyncMutationReceipt, UUID> {
	Optional<SyncMutationReceipt> findByUserIdAndMutationId(UUID userId, UUID mutationId);
}
