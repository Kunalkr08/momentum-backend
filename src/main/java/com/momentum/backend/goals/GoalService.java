package com.momentum.backend.goals;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.habits.Habit;
import com.momentum.backend.habits.HabitLog;
import com.momentum.backend.habits.HabitLogRepository;
import com.momentum.backend.habits.HabitRepository;
import com.momentum.backend.habits.HabitEnums.LogStatus;
import com.momentum.backend.habits.HabitScheduleCalculator;
import com.momentum.backend.sync.SyncChangeRecorder;
import com.momentum.backend.sync.SyncDtos;

@Service
public class GoalService {
	private final GoalRepository goals;
	private final GoalMilestoneRepository milestones;
	private final HabitRepository habits;
	private final HabitLogRepository logs;
	private final SyncChangeRecorder syncChanges;

	public GoalService(GoalRepository goals, GoalMilestoneRepository milestones,
			HabitRepository habits, HabitLogRepository logs, SyncChangeRecorder syncChanges) {
		this.goals = goals;
		this.milestones = milestones;
		this.habits = habits;
		this.logs = logs;
		this.syncChanges = syncChanges;
	}

	@Transactional(readOnly = true)
	public List<GoalDtos.GoalResponse> list(UUID userId) {
		return goals.findAllByUserIdAndDeletedAtIsNullOrderByStartDateDesc(userId)
				.stream().map(goal -> response(userId, goal)).toList();
	}

	@Transactional(readOnly = true)
	public GoalDtos.GoalResponse get(UUID userId, UUID goalId) {
		return response(userId, requireGoal(userId, goalId));
	}

	@Transactional
	public GoalDtos.GoalResponse save(UUID userId, UUID goalId, GoalDtos.GoalRequest request) {
		if (request.targetDateKey() != null && request.targetDateKey().isBefore(request.startDateKey())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_GOAL_DATES", "targetDateKey must not be before startDateKey");
		}
		Set<UUID> linkedHabitIds = request.linkedHabitIds() == null ? Set.of() : Set.copyOf(request.linkedHabitIds());
		if (!linkedHabitIds.isEmpty()
				&& habits.findAllByIdInAndUserIdAndDeletedAtIsNull(linkedHabitIds, userId).size() != linkedHabitIds.size()) {
			throw ApiException.notFound("One or more linked habits");
		}

		Goal goal;
		if (goalId == null) {
			goal = new Goal(request.id(), userId, request.title().strip(), request.description(),
					request.startDateKey(), request.targetDateKey(), request.status(), linkedHabitIds);
		} else {
			goal = requireGoal(userId, goalId);
			checkVersion(goal.getVersion(), request.expectedVersion());
			goal.update(request.title().strip(), request.description(), request.startDateKey(),
					request.targetDateKey(), request.status(), linkedHabitIds);
		}
		goal = goals.saveAndFlush(goal);
		updateMilestones(userId, goal.getId(), request.milestones() == null ? List.of() : request.milestones());
		GoalDtos.GoalResponse response = response(userId, goal);
		syncChanges.record(userId, SyncDtos.EntityType.GOAL, goal.getId(), goal.getVersion(), response);
		return response;
	}

	@Transactional
	public void delete(UUID userId, UUID goalId) {
		Goal goal = requireGoal(userId, goalId);
		goal.softDelete(Instant.now());
		goals.saveAndFlush(goal);
		milestones.findAllByUserIdAndGoalIdAndDeletedAtIsNullOrderByCreatedAtAsc(userId, goalId)
				.forEach(milestone -> {
					milestone.softDelete(Instant.now());
					milestones.saveAndFlush(milestone);
				});
		syncChanges.recordDelete(userId, SyncDtos.EntityType.GOAL, goalId, goal.getVersion());
	}

	private void updateMilestones(UUID userId, UUID goalId, List<GoalDtos.MilestoneRequest> requests) {
		Map<UUID, GoalMilestone> existing = milestones
				.findAllByUserIdAndGoalIdAndDeletedAtIsNullOrderByCreatedAtAsc(userId, goalId)
				.stream().collect(Collectors.toMap(GoalMilestone::getId, Function.identity()));
		Set<UUID> retainedIds = new HashSet<>();
		List<GoalMilestone> changed = new ArrayList<>();
		for (GoalDtos.MilestoneRequest request : requests) {
			if (request.id() == null) {
				Instant completedAt = request.completedAtEpochMillis() == null
						? null : Instant.ofEpochMilli(request.completedAtEpochMillis());
				changed.add(new GoalMilestone(null, userId, goalId, request.title().strip(),
						request.targetValue(), completedAt));
				continue;
			}
			GoalMilestone milestone = existing.get(request.id());
			if (milestone == null) {
				throw ApiException.notFound("Milestone");
			}
			checkVersion(milestone.getVersion(), request.expectedVersion());
			milestone.update(request.title().strip(), request.targetValue(),
					request.completedAtEpochMillis() == null ? null : Instant.ofEpochMilli(request.completedAtEpochMillis()));
			retainedIds.add(milestone.getId());
			changed.add(milestone);
		}
		existing.forEach((id, milestone) -> {
			if (!retainedIds.contains(id)) {
				milestone.softDelete(Instant.now());
			}
		});
		milestones.saveAll(changed);
	}

	private GoalDtos.GoalResponse response(UUID userId, Goal goal) {
		List<GoalDtos.MilestoneResponse> milestoneResponses = milestones
				.findAllByUserIdAndGoalIdAndDeletedAtIsNullOrderByCreatedAtAsc(userId, goal.getId())
				.stream().map(GoalService::milestoneResponse).toList();
		return new GoalDtos.GoalResponse(goal.getId(), goal.getTitle(), goal.getDescription(),
				goal.getStartDate(), goal.getTargetDate(), goal.getStatus(), goal.getLinkedHabitIds(),
				milestoneResponses, progressPercent(userId, goal, milestoneResponses),
				goal.getCreatedAt(), goal.getUpdatedAt(), goal.getVersion());
	}

	private double progressPercent(UUID userId, Goal goal, List<GoalDtos.MilestoneResponse> milestoneValues) {
		if (goal.getLinkedHabitIds().isEmpty()) {
			if (milestoneValues.isEmpty()) return 0;
			long completed = milestoneValues.stream().filter(milestone -> milestone.completedAtEpochMillis() != null).count();
			return 100.0 * completed / milestoneValues.size();
		}

		long completedTotal = 0;
		long plannedTotal = 0;
		for (Habit habit : habits.findAllByIdInAndUserIdAndDeletedAtIsNull(goal.getLinkedHabitIds(), userId)) {
			LocalDate end = LocalDate.now(ZoneId.of(habit.getTimeZoneId()));
			if (goal.getTargetDate() != null && goal.getTargetDate().isBefore(end)) end = goal.getTargetDate();
			LocalDate start = goal.getStartDate();
			if (end.isBefore(start)) continue;
			List<HabitLog> habitLogs = logs.findAllByUserIdAndHabitIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyAsc(
					userId, habit.getId(), start, end);
			HabitScheduleCalculator.Progress progress = HabitScheduleCalculator.calculate(habit, start, end, habitLogs);
			completedTotal += progress.completed();
			plannedTotal += progress.planned();
		}
		return plannedTotal == 0 ? 0 : Math.min(100.0, 100.0 * completedTotal / plannedTotal);
	}

	private Goal requireGoal(UUID userId, UUID goalId) {
		return goals.findByIdAndUserIdAndDeletedAtIsNull(goalId, userId)
				.orElseThrow(() -> ApiException.notFound("Goal"));
	}

	private static void checkVersion(long current, Long expected) {
		if (expected != null && expected != current) {
			throw ApiException.conflict("REVISION_CONFLICT", "The record has changed; reload it before updating");
		}
	}

	private static GoalDtos.MilestoneResponse milestoneResponse(GoalMilestone value) {
		return new GoalDtos.MilestoneResponse(value.getId(), value.getGoalId(), value.getTitle(),
				value.getTargetValue(), value.getCompletedAt() == null ? null : value.getCompletedAt().toEpochMilli(),
				value.getCreatedAt(), value.getUpdatedAt(), value.getVersion());
	}
}
