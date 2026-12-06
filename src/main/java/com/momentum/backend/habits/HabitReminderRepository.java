package com.momentum.backend.habits;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HabitReminderRepository extends JpaRepository<HabitReminder, UUID> {
	List<HabitReminder> findAllByUserIdAndHabitIdAndDeletedAtIsNullOrderByTimeMinutesAsc(UUID userId, UUID habitId);
	Optional<HabitReminder> findByIdAndUserIdAndHabitIdAndDeletedAtIsNull(UUID id, UUID userId, UUID habitId);
}
