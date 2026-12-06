package com.momentum.backend.habits;

import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import com.momentum.backend.habits.HabitEnums.Frequency;
import com.momentum.backend.habits.HabitEnums.HabitStatus;
import com.momentum.backend.habits.HabitEnums.TrackingType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "habit")
public class Habit extends OwnedRecord {
	@Column(nullable = false, length = 120)
	private String name;
	@Column(nullable = false, columnDefinition = "text")
	private String description;
	@Column(name = "category_id")
	private UUID categoryId;
	@Column(name = "icon_name", nullable = false, length = 80)
	private String iconName;
	@Column(name = "color_hex", nullable = false, length = 9)
	private String colorHex;
	@Enumerated(EnumType.STRING)
	@Column(name = "tracking_type", nullable = false, length = 24)
	private TrackingType trackingType;
	@Column(name = "target_value", nullable = false)
	private double targetValue;
	@Column(name = "target_unit", nullable = false, length = 32)
	private String targetUnit;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private Frequency frequency;
	@Column(name = "schedule_days_mask", nullable = false)
	private int scheduleDaysMask;
	@Column(name = "target_count_per_week", nullable = false)
	private int targetCountPerWeek;
	@Column(name = "rest_days_mask", nullable = false)
	private int restDaysMask;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private HabitStatus status;
	@Column(name = "time_zone_id", nullable = false, length = 64)
	private String timeZoneId;

	protected Habit() {
	}

	public Habit(
			UUID id, UUID userId, String name, String description, UUID categoryId,
			String iconName, String colorHex, TrackingType trackingType, double targetValue,
			String targetUnit, Frequency frequency, int scheduleDaysMask, int targetCountPerWeek,
			int restDaysMask, HabitStatus status, String timeZoneId) {
		super(id, userId);
		update(name, description, categoryId, iconName, colorHex, trackingType, targetValue,
				targetUnit, frequency, scheduleDaysMask, targetCountPerWeek, restDaysMask, status, timeZoneId);
	}

	public void update(
			String name, String description, UUID categoryId, String iconName, String colorHex,
			TrackingType trackingType, double targetValue, String targetUnit, Frequency frequency,
			int scheduleDaysMask, int targetCountPerWeek, int restDaysMask, HabitStatus status,
			String timeZoneId) {
		this.name = name;
		this.description = description;
		this.categoryId = categoryId;
		this.iconName = iconName;
		this.colorHex = colorHex;
		this.trackingType = trackingType;
		this.targetValue = targetValue;
		this.targetUnit = targetUnit;
		this.frequency = frequency;
		this.scheduleDaysMask = scheduleDaysMask;
		this.targetCountPerWeek = targetCountPerWeek;
		this.restDaysMask = restDaysMask;
		this.status = status;
		this.timeZoneId = timeZoneId;
	}

	public void detachCategory() {
		this.categoryId = null;
	}

	public String getName() { return name; }
	public String getDescription() { return description; }
	public UUID getCategoryId() { return categoryId; }
	public String getIconName() { return iconName; }
	public String getColorHex() { return colorHex; }
	public TrackingType getTrackingType() { return trackingType; }
	public double getTargetValue() { return targetValue; }
	public String getTargetUnit() { return targetUnit; }
	public Frequency getFrequency() { return frequency; }
	public int getScheduleDaysMask() { return scheduleDaysMask; }
	public int getTargetCountPerWeek() { return targetCountPerWeek; }
	public int getRestDaysMask() { return restDaysMask; }
	public HabitStatus getStatus() { return status; }
	public String getTimeZoneId() { return timeZoneId; }
}
