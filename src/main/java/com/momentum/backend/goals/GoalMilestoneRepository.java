package com.momentum.backend.goals;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GoalMilestoneRepository extends JpaRepository<GoalMilestone, UUID> {
	List<GoalMilestone> findAllByUserIdAndGoalIdAndDeletedAtIsNullOrderByCreatedAtAsc(UUID userId, UUID goalId);
	Optional<GoalMilestone> findByIdAndUserIdAndGoalIdAndDeletedAtIsNull(UUID id, UUID userId, UUID goalId);
}
