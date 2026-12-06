package com.momentum.backend.activity;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyActivityRepository extends JpaRepository<DailyActivity, UUID> {
	Optional<DailyActivity> findByUserIdAndDateKeyAndDeletedAtIsNull(UUID userId, LocalDate dateKey);
	List<DailyActivity> findAllByUserIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyAsc(
			UUID userId, LocalDate from, LocalDate to);
}
