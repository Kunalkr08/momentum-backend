package com.momentum.backend.journal;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyJournalRepository extends JpaRepository<DailyJournal, UUID> {
	List<DailyJournal> findAllByUserIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyDesc(
			UUID userId, LocalDate from, LocalDate to);
	Optional<DailyJournal> findByUserIdAndDateKeyAndDeletedAtIsNull(UUID userId, LocalDate dateKey);
}
