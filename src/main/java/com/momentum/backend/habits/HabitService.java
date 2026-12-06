package com.momentum.backend.habits;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.sync.SyncChangeRecorder;
import com.momentum.backend.sync.SyncDtos;
import com.momentum.backend.habits.HabitEnums.HabitStatus;

@Service
public class HabitService {
	private final HabitRepository habits;
	private final HabitCategoryRepository categories;
	private final HabitLogRepository logs;
	private final HabitReminderRepository reminders;
	private final SyncChangeRecorder syncChanges;

	public HabitService(
			HabitRepository habits,
			HabitCategoryRepository categories,
			HabitLogRepository logs,
			HabitReminderRepository reminders,
			SyncChangeRecorder syncChanges) {
		this.habits = habits;
		this.categories = categories;
		this.logs = logs;
		this.reminders = reminders;
		this.syncChanges = syncChanges;
	}

	@Transactional(readOnly = true)
	public List<HabitDtos.CategoryResponse> categories(UUID userId) {
		return categories.findAllByUserIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(userId)
				.stream().map(HabitService::categoryResponse).toList();
	}

	@Transactional
	public HabitDtos.CategoryResponse saveCategory(UUID userId, UUID categoryId, HabitDtos.CategoryRequest request) {
		HabitCategory category;
		if (categoryId == null) {
			category = new HabitCategory(request.id(), userId, request.name().strip(),
					request.iconName(), request.colorHex(), request.sortOrder());
		} else {
			category = categories.findByIdAndUserIdAndDeletedAtIsNull(categoryId, userId)
					.orElseThrow(() -> ApiException.notFound("Category"));
			checkVersion(category.getVersion(), request.expectedVersion());
			category.update(request.name().strip(), request.iconName(), request.colorHex(), request.sortOrder());
		}
		HabitCategory saved = categories.saveAndFlush(category);
		HabitDtos.CategoryResponse response = categoryResponse(saved);
		syncChanges.record(userId, SyncDtos.EntityType.HABIT_CATEGORY, saved.getId(), saved.getVersion(), response);
		return response;
	}

	@Transactional
	public void deleteCategory(UUID userId, UUID categoryId) {
		HabitCategory category = categories.findByIdAndUserIdAndDeletedAtIsNull(categoryId, userId)
				.orElseThrow(() -> ApiException.notFound("Category"));
		category.softDelete(Instant.now());
		categories.saveAndFlush(category);
		syncChanges.recordDelete(userId, SyncDtos.EntityType.HABIT_CATEGORY, categoryId, category.getVersion());
		for (Habit habit : habits.findAllByUserIdAndCategoryIdAndDeletedAtIsNull(userId, categoryId)) {
			habit.detachCategory();
			Habit saved = habits.saveAndFlush(habit);
			syncChanges.record(userId, SyncDtos.EntityType.HABIT, saved.getId(), saved.getVersion(), habitResponse(saved));
		}
	}

	@Transactional(readOnly = true)
	public List<HabitDtos.HabitResponse> habits(UUID userId, boolean includeArchived) {
		List<Habit> values = includeArchived
				? habits.findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId)
				: habits.findAllByUserIdAndDeletedAtIsNullAndStatusNotOrderByCreatedAtDesc(userId, HabitStatus.ARCHIVED);
		return values.stream().map(HabitService::habitResponse).toList();
	}

	@Transactional(readOnly = true)
	public HabitDtos.HabitResponse habit(UUID userId, UUID habitId) {
		return habitResponse(requireHabit(userId, habitId));
	}

	@Transactional
	public HabitDtos.HabitResponse saveHabit(UUID userId, UUID habitId, HabitDtos.HabitRequest request) {
		validateHabitRequest(request);
		if (request.categoryId() != null) {
			categories.findByIdAndUserIdAndDeletedAtIsNull(request.categoryId(), userId)
					.orElseThrow(() -> ApiException.notFound("Category"));
		}
		Habit habit;
		if (habitId == null) {
			habit = new Habit(request.id(), userId, request.name().strip(), request.description(),
					request.categoryId(), request.iconName(), request.colorHex(), request.trackingType(),
					request.targetValue(), request.targetUnit(), request.frequency(), request.scheduleDaysMask(),
					request.targetCountPerWeek(), request.restDaysMask(), request.status(), request.timeZoneId());
		} else {
			habit = requireHabit(userId, habitId);
			checkVersion(habit.getVersion(), request.expectedVersion());
			habit.update(request.name().strip(), request.description(), request.categoryId(), request.iconName(),
					request.colorHex(), request.trackingType(), request.targetValue(), request.targetUnit(),
					request.frequency(), request.scheduleDaysMask(), request.targetCountPerWeek(),
					request.restDaysMask(), request.status(), request.timeZoneId());
		}
		Habit saved = habits.saveAndFlush(habit);
		HabitDtos.HabitResponse response = habitResponse(saved);
		syncChanges.record(userId, SyncDtos.EntityType.HABIT, saved.getId(), saved.getVersion(), response);
		return response;
	}

	@Transactional
	public void deleteHabit(UUID userId, UUID habitId) {
		Habit habit = requireHabit(userId, habitId);
		habit.softDelete(Instant.now());
		habits.saveAndFlush(habit);
		syncChanges.recordDelete(userId, SyncDtos.EntityType.HABIT, habitId, habit.getVersion());
	}

	@Transactional(readOnly = true)
	public List<HabitDtos.HabitLogResponse> logs(UUID userId, LocalDate from, LocalDate to, UUID habitId) {
		validateDateRange(from, to);
		List<HabitLog> values = habitId == null
				? logs.findAllByUserIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyAsc(userId, from, to)
				: logs.findAllByUserIdAndHabitIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyAsc(userId, habitId, from, to);
		return values.stream().map(HabitService::logResponse).toList();
	}

	@Transactional
	public HabitDtos.HabitLogResponse saveLog(UUID userId, HabitDtos.HabitLogRequest request) {
		requireHabit(userId, request.habitId());
		HabitLog log = logs.findByUserIdAndHabitIdAndDateKeyAndDeletedAtIsNull(
				userId, request.habitId(), request.dateKey()).orElse(null);
		if (log == null) {
			Instant recordedAt = request.recordedAtEpochMillis() == null
					? Instant.now() : Instant.ofEpochMilli(request.recordedAtEpochMillis());
			log = new HabitLog(request.id(), userId, request.habitId(), request.dateKey(), request.value(),
					request.targetValueSnapshot(), request.unitSnapshot(), request.status(),
					request.startTimeMinutes(), request.endTimeMinutes(), request.note(), recordedAt);
		} else {
			checkVersion(log.getVersion(), request.expectedVersion());
			log.update(request.value(), request.targetValueSnapshot(), request.unitSnapshot(), request.status(),
					request.startTimeMinutes(), request.endTimeMinutes(), request.note());
		}
		HabitLog saved = logs.saveAndFlush(log);
		HabitDtos.HabitLogResponse response = logResponse(saved);
		syncChanges.record(userId, SyncDtos.EntityType.HABIT_LOG, saved.getId(), saved.getVersion(), response);
		return response;
	}

	@Transactional
	public void deleteLog(UUID userId, UUID logId) {
		HabitLog log = logs.findByIdAndUserIdAndDeletedAtIsNull(logId, userId)
				.orElseThrow(() -> ApiException.notFound("Habit log"));
		log.softDelete(Instant.now());
		logs.saveAndFlush(log);
		syncChanges.recordDelete(userId, SyncDtos.EntityType.HABIT_LOG, logId, log.getVersion());
	}

	@Transactional(readOnly = true)
	public List<HabitDtos.ReminderResponse> reminders(UUID userId, UUID habitId) {
		requireHabit(userId, habitId);
		return reminders.findAllByUserIdAndHabitIdAndDeletedAtIsNullOrderByTimeMinutesAsc(userId, habitId)
				.stream().map(HabitService::reminderResponse).toList();
	}

	@Transactional
	public HabitDtos.ReminderResponse saveReminder(UUID userId, UUID habitId, UUID reminderId,
			HabitDtos.ReminderRequest request) {
		requireHabit(userId, habitId);
		HabitReminder reminder;
		if (reminderId == null) {
			reminder = new HabitReminder(request.id(), userId, habitId, request.timeMinutes(),
					request.daysOfWeekMask(), request.enabled());
		} else {
			reminder = reminders.findByIdAndUserIdAndHabitIdAndDeletedAtIsNull(reminderId, userId, habitId)
					.orElseThrow(() -> ApiException.notFound("Reminder"));
			checkVersion(reminder.getVersion(), request.expectedVersion());
			reminder.update(request.timeMinutes(), request.daysOfWeekMask(), request.enabled());
		}
		HabitReminder saved = reminders.saveAndFlush(reminder);
		HabitDtos.ReminderResponse response = reminderResponse(saved);
		syncChanges.record(userId, SyncDtos.EntityType.HABIT_REMINDER, saved.getId(), saved.getVersion(), response);
		return response;
	}

	@Transactional
	public void deleteReminder(UUID userId, UUID habitId, UUID reminderId) {
		HabitReminder reminder = reminders.findByIdAndUserIdAndHabitIdAndDeletedAtIsNull(reminderId, userId, habitId)
				.orElseThrow(() -> ApiException.notFound("Reminder"));
		reminder.softDelete(Instant.now());
		reminders.saveAndFlush(reminder);
		syncChanges.recordDelete(userId, SyncDtos.EntityType.HABIT_REMINDER, reminderId, reminder.getVersion());
	}

	private Habit requireHabit(UUID userId, UUID habitId) {
		return habits.findByIdAndUserIdAndDeletedAtIsNull(habitId, userId)
				.orElseThrow(() -> ApiException.notFound("Habit"));
	}

	private static void validateHabitRequest(HabitDtos.HabitRequest request) {
		if (!Double.isFinite(request.targetValue())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TARGET", "targetValue must be finite");
		}
		try {
			ZoneId.of(request.timeZoneId());
		} catch (RuntimeException exception) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TIME_ZONE", "timeZoneId must be a valid IANA zone");
		}
	}

	private static void validateDateRange(LocalDate from, LocalDate to) {
		if (from.isAfter(to) || from.plusDays(366).isBefore(to)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "Date range must be ordered and no longer than 367 days");
		}
	}

	private static void checkVersion(long current, Long expected) {
		if (expected != null && expected != current) {
			throw ApiException.conflict("REVISION_CONFLICT", "The record has changed; reload it before updating");
		}
	}

	private static HabitDtos.CategoryResponse categoryResponse(HabitCategory value) {
		return new HabitDtos.CategoryResponse(value.getId(), value.getName(), value.getIconName(),
				value.getColorHex(), value.getSortOrder(), value.getCreatedAt(), value.getUpdatedAt(), value.getVersion());
	}

	private static HabitDtos.HabitResponse habitResponse(Habit value) {
		return new HabitDtos.HabitResponse(value.getId(), value.getName(), value.getDescription(), value.getCategoryId(),
				value.getIconName(), value.getColorHex(), value.getTrackingType(), value.getTargetValue(),
				value.getTargetUnit(), value.getFrequency(), value.getScheduleDaysMask(), value.getTargetCountPerWeek(),
				value.getRestDaysMask(), value.getStatus(), value.getTimeZoneId(), value.getCreatedAt(),
				value.getUpdatedAt(), value.getDeletedAt(), value.getVersion());
	}

	private static HabitDtos.HabitLogResponse logResponse(HabitLog value) {
		return new HabitDtos.HabitLogResponse(value.getId(), value.getHabitId(), value.getDateKey(), value.getValue(),
				value.getTargetValueSnapshot(), value.getUnitSnapshot(), value.getStatus(), value.getStartTimeMinutes(),
				value.getEndTimeMinutes(), value.getNote(), value.getRecordedAt().toEpochMilli(), value.getCreatedAt(),
				value.getUpdatedAt(), value.getVersion());
	}

	private static HabitDtos.ReminderResponse reminderResponse(HabitReminder value) {
		return new HabitDtos.ReminderResponse(value.getId(), value.getHabitId(), value.getTimeMinutes(),
				value.getDaysOfWeekMask(), value.isEnabled(), value.getCreatedAt(), value.getUpdatedAt(), value.getVersion());
	}
}
