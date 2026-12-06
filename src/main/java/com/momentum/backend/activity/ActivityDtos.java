package com.momentum.backend.activity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import com.momentum.backend.activity.ActivityEnums.DataSource;
import com.momentum.backend.activity.ActivityEnums.PreferredSource;

public final class ActivityDtos {
	private ActivityDtos() {
	}

	public record HourlyStepRequest(@PositiveOrZero long hourStartEpochMillis, @PositiveOrZero long steps) {
	}

	public record SummaryRequest(
			UUID id,
			@PositiveOrZero long totalSteps,
			@PositiveOrZero double distanceMeters,
			@PositiveOrZero double estimatedCalories,
			@PositiveOrZero int activeMinutes,
			@Positive int stepGoal,
			@NotNull DataSource dataSource,
			Instant lastSyncedAt,
			@Valid List<HourlyStepRequest> hourlySteps,
			Long expectedVersion) {
	}

	public record HourlyStepResponse(long hourStartEpochMillis, long steps) {
	}

	public record SummaryResponse(
			UUID id,
			LocalDate dateKey,
			long totalSteps,
			double distanceMeters,
			double estimatedCalories,
			int activeMinutes,
			int stepGoal,
			DataSource dataSource,
			Instant lastSyncedAt,
			Instant createdAt,
			Instant updatedAt,
			long version,
			List<HourlyStepResponse> hourlySteps) {
	}

	public record SettingsRequest(
			@Min(1) @Max(100_000) int dailyStepGoal,
			@NotNull PreferredSource preferredDataSource,
			boolean automaticSyncEnabled,
			Long expectedVersion) {
	}

	public record SettingsResponse(
			UUID id, int dailyStepGoal, PreferredSource preferredDataSource,
			boolean automaticSyncEnabled, Instant updatedAt, long version) {
	}

	public record StatisticsResponse(
			LocalDate fromDate,
			LocalDate toDate,
			int daysWithData,
			long totalSteps,
			double averageSteps,
			long bestDaySteps,
			LocalDate bestDay,
			double distanceMetersEstimate,
			double caloriesEstimate,
			long activeMinutes) {
	}
}
