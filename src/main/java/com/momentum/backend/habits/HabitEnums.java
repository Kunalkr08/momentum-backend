package com.momentum.backend.habits;

public final class HabitEnums {
	private HabitEnums() {
	}

	public enum TrackingType {
		BOOLEAN, NUMERIC, DURATION, COUNT, TIME_BASED
	}

	public enum Frequency {
		DAILY, WEEKLY
	}

	public enum HabitStatus {
		ACTIVE, PAUSED, ARCHIVED
	}

	public enum LogStatus {
		IN_PROGRESS, COMPLETED, SKIPPED
	}
}
