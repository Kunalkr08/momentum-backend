package com.momentum.backend.habits;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HabitCategoryRepository extends JpaRepository<HabitCategory, UUID> {
	List<HabitCategory> findAllByUserIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(UUID userId);
	Optional<HabitCategory> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
