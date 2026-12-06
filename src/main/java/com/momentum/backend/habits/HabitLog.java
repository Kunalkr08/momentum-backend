package com.momentum.backend.habits;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import com.momentum.backend.habits.HabitEnums.LogStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "habit_log")
public class HabitLog extends OwnedRecord {
	@Column(name = "habit_id", nullable = false)
	private UUID habitId;
	@Column(name = "date_key", nullable = false)
	private LocalDate dateKey;
	@Column(nullable = false)
	private double value;
	@Column(name = "target_value_snapshot", nullable = false)
	private double targetValueSnapshot;
	@Column(name = "unit_snapshot", nullable = false, length = 32)
	private String unitSnapshot;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private LogStatus status;
	@Column(name = "start_time_minutes")
	private Integer startTimeMinutes;
	@Column(name = "end_time_minutes")
	private Integer endTimeMinutes;
	@Column(columnDefinition = "text")
	private String note;
	@Column(name = "recorded_at", nullable = false)
	private Instant recordedAt;

	protected HabitLog() {
	}

	public HabitLog(UUID id, UUID userId, UUID habitId, LocalDate dateKey, double value,
			double targetValueSnapshot, String unitSnapshot, LogStatus status,
			Integer startTimeMinutes, Integer endTimeMinutes, String note, Instant recordedAt) {
		super(id, userId);
		this.habitId = habitId;
		update(value, targetValueSnapshot, unitSnapshot, status, startTimeMinutes, endTimeMinutes, note);
		this.dateKey = dateKey;
		this.recordedAt = recordedAt == null ? Instant.now() : recordedAt;
	}

	public void update(double value, double targetValueSnapshot, String unitSnapshot, LogStatus status,
			Integer startTimeMinutes, Integer endTimeMinutes, String note) {
		this.value = value;
		this.targetValueSnapshot = targetValueSnapshot;
		this.unitSnapshot = unitSnapshot;
		this.status = status;
		this.startTimeMinutes = startTimeMinutes;
		this.endTimeMinutes = endTimeMinutes;
		this.note = note;
	}

	public UUID getHabitId() { return habitId; }
	public LocalDate getDateKey() { return dateKey; }
	public double getValue() { return value; }
	public double getTargetValueSnapshot() { return targetValueSnapshot; }
	public String getUnitSnapshot() { return unitSnapshot; }
	public LogStatus getStatus() { return status; }
	public Integer getStartTimeMinutes() { return startTimeMinutes; }
	public Integer getEndTimeMinutes() { return endTimeMinutes; }
	public String getNote() { return note; }
	public Instant getRecordedAt() { return recordedAt; }
}
