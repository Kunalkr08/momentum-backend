package com.momentum.backend.goals;

import java.time.Instant;
import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "goal_milestone")
public class GoalMilestone extends OwnedRecord {
	@Column(name = "goal_id", nullable = false)
	private UUID goalId;
	@Column(nullable = false, length = 160)
	private String title;
	@Column(name = "target_value")
	private Double targetValue;
	@Column(name = "completed_at")
	private Instant completedAt;

	protected GoalMilestone() {
	}

	public GoalMilestone(UUID id, UUID userId, UUID goalId, String title, Double targetValue, Instant completedAt) {
		super(id, userId);
		this.goalId = goalId;
		update(title, targetValue, completedAt);
	}

	public void update(String title, Double targetValue, Instant completedAt) {
		this.title = title;
		this.targetValue = targetValue;
		this.completedAt = completedAt;
	}

	public UUID getGoalId() { return goalId; }
	public String getTitle() { return title; }
	public Double getTargetValue() { return targetValue; }
	public Instant getCompletedAt() { return completedAt; }
}
