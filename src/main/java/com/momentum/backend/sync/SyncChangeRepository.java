package com.momentum.backend.sync;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SyncChangeRepository extends JpaRepository<SyncChange, Long> {
	List<SyncChange> findAllByUserIdAndSequenceIdGreaterThanOrderBySequenceIdAsc(
			UUID userId, long cursor, Pageable pageable);
	Optional<SyncChange> findFirstByUserIdAndEntityTypeAndEntityIdOrderBySequenceIdDesc(
			UUID userId, SyncDtos.EntityType entityType, UUID entityId);
}
