package com.momentum.backend.activity;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ActivityHourlyRepository extends JpaRepository<ActivityHourlyRecord, UUID> {
	List<ActivityHourlyRecord> findAllByUserIdAndDateKeyOrderByHourStartAsc(UUID userId, LocalDate dateKey);

	@Modifying
	@Query("delete from ActivityHourlyRecord a where a.userId = :userId and a.dateKey = :dateKey")
	void deleteForDate(@Param("userId") UUID userId, @Param("dateKey") LocalDate dateKey);
}
