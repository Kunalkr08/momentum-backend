package com.momentum.backend.sync;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class SyncDtos {
	private SyncDtos() {
	}

	public enum EntityType {
		HABIT_CATEGORY, HABIT, HABIT_LOG, HABIT_REMINDER, ACTIVITY_SUMMARY,
		ACTIVITY_SETTINGS, FINANCE_CATEGORY, TRANSACTION, BUDGET, GOAL, JOURNAL
	}

	public enum Operation {
		UPSERT, DELETE
	}

	public enum UploadStatus {
		ACCEPTED, CONFLICT, REJECTED
	}

	public record MutationRequest(
			@NotNull UUID mutationId,
			@NotNull EntityType entityType,
			@NotNull UUID entityId,
			@NotNull Operation operation,
			@Min(0) Long baseVersion,
			@NotNull JsonNode payload) {
	}

	public record SyncRequest(
			@Min(0) Long cursor,
			@Valid @NotNull @Size(max = 100) List<MutationRequest> changes,
			@Min(1) @Max(200) Integer pageSize) {
	}

	public record UploadResult(
			UUID mutationId,
			EntityType entityType,
			UUID entityId,
			UploadStatus status,
			Long serverVersion,
			String code,
			String message,
			boolean replayed) {
	}

	public record RemoteChange(
			long cursor,
			EntityType entityType,
			UUID entityId,
			Operation operation,
			long version,
			Instant updatedAt,
			JsonNode payload) {
	}

	public record SyncResponse(
			List<UploadResult> uploads,
			List<RemoteChange> changes,
			long nextCursor,
			boolean hasMore,
			Instant synchronizedAt) {
	}

	public record ReminderPayload(
			@NotNull UUID habitId,
			UUID id,
			@Min(0) @Max(1439) int timeMinutes,
			@Min(0) @Max(127) int daysOfWeekMask,
			boolean enabled,
			Long expectedVersion) {
	}

	public record ActivityPayload(
			@NotNull LocalDate dateKey,
			UUID id,
			@Min(0) long totalSteps,
			@Min(0) double distanceMeters,
			@Min(0) double estimatedCalories,
			@Min(0) int activeMinutes,
			@Min(1) int stepGoal,
			@NotNull com.momentum.backend.activity.ActivityEnums.DataSource dataSource,
			Instant lastSyncedAt,
			List<com.momentum.backend.activity.ActivityDtos.HourlyStepRequest> hourlySteps,
			Long expectedVersion) {
	}
}
