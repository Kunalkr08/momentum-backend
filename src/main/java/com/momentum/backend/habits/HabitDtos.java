package com.momentum.backend.habits;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.momentum.backend.habits.HabitEnums.Frequency;
import com.momentum.backend.habits.HabitEnums.HabitStatus;
import com.momentum.backend.habits.HabitEnums.LogStatus;
import com.momentum.backend.habits.HabitEnums.TrackingType;

public final class HabitDtos {
	private HabitDtos() {
	}

	public record CategoryRequest(
			UUID id,
			@NotBlank @Size(max = 80) String name,
			@NotBlank @Size(max = 80) String iconName,
			@NotBlank @Size(max = 9) String colorHex,
			@Min(0) int sortOrder,
			Long expectedVersion) {
	}

	public record CategoryResponse(
			UUID id, String name, String iconName, String colorHex, int sortOrder,
			Instant createdAt, Instant updatedAt, long version) {
	}

	public record HabitRequest(
			UUID id,
			@NotBlank @Size(max = 120) String name,
			@NotNull String description,
			UUID categoryId,
			@NotBlank @Size(max = 80) String iconName,
			@NotBlank @Size(max = 9) String colorHex,
			@NotNull TrackingType trackingType,
			@DecimalMin("0.0") double targetValue,
			@NotNull @Size(max = 32) String targetUnit,
			@NotNull Frequency frequency,
			@Min(0) @Max(127) int scheduleDaysMask,
			@Min(1) @Max(7) int targetCountPerWeek,
			@Min(0) @Max(127) int restDaysMask,
			@NotNull HabitStatus status,
			@NotBlank @Size(max = 64) String timeZoneId,
			Long expectedVersion) {
	}

	public record HabitResponse(
			UUID id, String name, String description, UUID categoryId, String iconName,
			String colorHex, TrackingType trackingType, double targetValue, String targetUnit,
			Frequency frequency, int scheduleDaysMask, int targetCountPerWeek, int restDaysMask,
			HabitStatus status, String timeZoneId, Instant createdAt, Instant updatedAt,
			Instant deletedAt, long version) {
	}

	public record HabitLogRequest(
			UUID id,
			@NotNull UUID habitId,
			@NotNull LocalDate dateKey,
			@DecimalMin("0.0") double value,
			@DecimalMin("0.0") double targetValueSnapshot,
			@NotNull @Size(max = 32) String unitSnapshot,
			@NotNull LogStatus status,
			@Min(0) @Max(1439) Integer startTimeMinutes,
			@Min(0) @Max(1439) Integer endTimeMinutes,
			@Size(max = 4000) String note,
			Long recordedAtEpochMillis,
			Long expectedVersion) {
	}

	public record HabitLogResponse(
			UUID id, UUID habitId, LocalDate dateKey, double value, double targetValueSnapshot,
			String unitSnapshot, LogStatus status, Integer startTimeMinutes, Integer endTimeMinutes,
			String note, long recordedAtEpochMillis, Instant createdAt, Instant updatedAt, long version) {
	}

	public record ReminderRequest(
			UUID id,
			@Min(0) @Max(1439) int timeMinutes,
			@Min(0) @Max(127) int daysOfWeekMask,
			boolean enabled,
			Long expectedVersion) {
	}

	public record ReminderResponse(
			UUID id, UUID habitId, int timeMinutes, int daysOfWeekMask, boolean enabled,
			Instant createdAt, Instant updatedAt, long version) {
	}
}
