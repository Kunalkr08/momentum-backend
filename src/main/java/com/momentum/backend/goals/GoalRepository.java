package com.momentum.backend.goals;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GoalRepository extends JpaRepository<Goal, UUID> {
	List<Goal> findAllByUserIdAndDeletedAtIsNullOrderByStartDateDesc(UUID userId);
	Optional<Goal> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
