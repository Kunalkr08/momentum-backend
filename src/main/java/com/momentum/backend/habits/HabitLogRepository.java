package com.momentum.backend.habits;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HabitLogRepository extends JpaRepository<HabitLog, UUID> {
	List<HabitLog> findAllByUserIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyAsc(
			UUID userId, LocalDate from, LocalDate to);
	List<HabitLog> findAllByUserIdAndHabitIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyAsc(
			UUID userId, UUID habitId, LocalDate from, LocalDate to);
	Optional<HabitLog> findByUserIdAndHabitIdAndDateKeyAndDeletedAtIsNull(
			UUID userId, UUID habitId, LocalDate dateKey);
	Optional<HabitLog> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
