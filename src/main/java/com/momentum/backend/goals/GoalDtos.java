package com.momentum.backend.goals;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.momentum.backend.goals.GoalEnums.GoalStatus;

public final class GoalDtos {
	private GoalDtos() {
	}

	public record MilestoneRequest(
			UUID id,
			@NotBlank @Size(max = 160) String title,
			@DecimalMin("0.0") Double targetValue,
			Long completedAtEpochMillis,
			Long expectedVersion) {
	}

	public record GoalRequest(
			UUID id,
			@NotBlank @Size(max = 160) String title,
			@NotNull String description,
			@NotNull LocalDate startDateKey,
			LocalDate targetDateKey,
			@NotNull GoalStatus status,
			Set<UUID> linkedHabitIds,
			@Valid List<MilestoneRequest> milestones,
			Long expectedVersion) {
	}

	public record MilestoneResponse(
			UUID id, UUID goalId, String title, Double targetValue, Long completedAtEpochMillis,
			Instant createdAt, Instant updatedAt, long version) {
	}

	public record GoalResponse(
			UUID id, String title, String description, LocalDate startDateKey, LocalDate targetDateKey,
			GoalStatus status, Set<UUID> linkedHabitIds, List<MilestoneResponse> milestones,
			double progressPercent, Instant createdAt, Instant updatedAt, long version) {
	}
}
