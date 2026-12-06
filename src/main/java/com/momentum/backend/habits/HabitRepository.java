package com.momentum.backend.habits;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.momentum.backend.habits.HabitEnums.HabitStatus;

public interface HabitRepository extends JpaRepository<Habit, UUID> {
	List<Habit> findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID userId);
	List<Habit> findAllByUserIdAndDeletedAtIsNullAndStatusNotOrderByCreatedAtDesc(UUID userId, HabitStatus status);
	List<Habit> findAllByUserIdAndDeletedAtIsNullAndStatusOrderByCreatedAtDesc(UUID userId, HabitStatus status);
	Optional<Habit> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
	List<Habit> findAllByIdInAndUserIdAndDeletedAtIsNull(Collection<UUID> ids, UUID userId);
	List<Habit> findAllByUserIdAndCategoryIdAndDeletedAtIsNull(UUID userId, UUID categoryId);

	@Modifying
	@Query("update Habit h set h.categoryId = null, h.updatedAt = :updatedAt, h.version = h.version + 1 where h.userId = :userId and h.categoryId = :categoryId and h.deletedAt is null")
	void clearCategoryReferences(@Param("userId") UUID userId, @Param("categoryId") UUID categoryId, @Param("updatedAt") Instant updatedAt);
}
