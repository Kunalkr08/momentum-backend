package com.momentum.backend.activity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import com.momentum.backend.activity.ActivityEnums.DataSource;
import com.momentum.backend.common.OwnedRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "daily_activity")
public class DailyActivity extends OwnedRecord {
	@Column(name = "date_key", nullable = false)
	private LocalDate dateKey;
	@Column(name = "total_steps", nullable = false)
	private long totalSteps;
	@Column(name = "distance_meters", nullable = false)
	private double distanceMeters;
	@Column(name = "estimated_calories", nullable = false)
	private double estimatedCalories;
	@Column(name = "active_minutes", nullable = false)
	private int activeMinutes;
	@Column(name = "step_goal", nullable = false)
	private int stepGoal;
	@Enumerated(EnumType.STRING)
	@Column(name = "data_source", nullable = false, length = 24)
	private DataSource dataSource;
	@Column(name = "last_synced_at", nullable = false)
	private Instant lastSyncedAt;

	protected DailyActivity() {
	}

	public DailyActivity(UUID id, UUID userId, LocalDate dateKey, long totalSteps, double distanceMeters,
			double estimatedCalories, int activeMinutes, int stepGoal, DataSource dataSource, Instant lastSyncedAt) {
		super(id, userId);
		this.dateKey = dateKey;
		update(totalSteps, distanceMeters, estimatedCalories, activeMinutes, stepGoal, dataSource, lastSyncedAt);
	}

	public void update(long totalSteps, double distanceMeters, double estimatedCalories, int activeMinutes,
			int stepGoal, DataSource dataSource, Instant lastSyncedAt) {
		this.totalSteps = totalSteps;
		this.distanceMeters = distanceMeters;
		this.estimatedCalories = estimatedCalories;
		this.activeMinutes = activeMinutes;
		this.stepGoal = stepGoal;
		this.dataSource = dataSource;
		this.lastSyncedAt = lastSyncedAt;
	}

	public LocalDate getDateKey() { return dateKey; }
	public long getTotalSteps() { return totalSteps; }
	public double getDistanceMeters() { return distanceMeters; }
	public double getEstimatedCalories() { return estimatedCalories; }
	public int getActiveMinutes() { return activeMinutes; }
	public int getStepGoal() { return stepGoal; }
	public DataSource getDataSource() { return dataSource; }
	public Instant getLastSyncedAt() { return lastSyncedAt; }
}
