package com.momentum.backend.habits;

import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "habit_reminder")
public class HabitReminder extends OwnedRecord {
	@Column(name = "habit_id", nullable = false)
	private UUID habitId;
	@Column(name = "time_minutes", nullable = false)
	private int timeMinutes;
	@Column(name = "days_of_week_mask", nullable = false)
	private int daysOfWeekMask;
	@Column(nullable = false)
	private boolean enabled;

	protected HabitReminder() {
	}

	public HabitReminder(UUID id, UUID userId, UUID habitId, int timeMinutes, int daysOfWeekMask, boolean enabled) {
		super(id, userId);
		this.habitId = habitId;
		this.update(timeMinutes, daysOfWeekMask, enabled);
	}

	public void update(int timeMinutes, int daysOfWeekMask, boolean enabled) {
		this.timeMinutes = timeMinutes;
		this.daysOfWeekMask = daysOfWeekMask;
		this.enabled = enabled;
	}

	public UUID getHabitId() { return habitId; }
	public int getTimeMinutes() { return timeMinutes; }
	public int getDaysOfWeekMask() { return daysOfWeekMask; }
	public boolean isEnabled() { return enabled; }
}
