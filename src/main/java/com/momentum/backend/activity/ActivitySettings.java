package com.momentum.backend.activity;

import java.util.UUID;
import com.momentum.backend.activity.ActivityEnums.PreferredSource;
import com.momentum.backend.common.OwnedRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "activity_settings")
public class ActivitySettings extends OwnedRecord {
	@Column(name = "daily_step_goal", nullable = false)
	private int dailyStepGoal;
	@Enumerated(EnumType.STRING)
	@Column(name = "preferred_data_source", nullable = false, length = 24)
	private PreferredSource preferredDataSource;
	@Column(name = "automatic_sync_enabled", nullable = false)
	private boolean automaticSyncEnabled;

	protected ActivitySettings() {
	}

	public ActivitySettings(UUID userId, int dailyStepGoal, PreferredSource preferredDataSource,
			boolean automaticSyncEnabled) {
		super(null, userId);
		update(dailyStepGoal, preferredDataSource, automaticSyncEnabled);
	}

	public ActivitySettings(UUID id, UUID userId, int dailyStepGoal, PreferredSource preferredDataSource,
			boolean automaticSyncEnabled) {
		super(id, userId);
		update(dailyStepGoal, preferredDataSource, automaticSyncEnabled);
	}

	public void update(int dailyStepGoal, PreferredSource preferredDataSource, boolean automaticSyncEnabled) {
		this.dailyStepGoal = dailyStepGoal;
		this.preferredDataSource = preferredDataSource;
		this.automaticSyncEnabled = automaticSyncEnabled;
	}

	public int getDailyStepGoal() { return dailyStepGoal; }
	public PreferredSource getPreferredDataSource() { return preferredDataSource; }
	public boolean isAutomaticSyncEnabled() { return automaticSyncEnabled; }
}
