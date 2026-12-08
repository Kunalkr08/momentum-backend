package com.momentum.backend.activity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.momentum.backend.activity.ActivityEnums.PreferredSource;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.sync.SyncChangeRecorder;
import com.momentum.backend.sync.SyncDtos;

@Service
public class ActivityService {
	private final DailyActivityRepository activities;
	private final ActivityHourlyRepository hourlyRecords;
	private final ActivitySettingsRepository settings;
	private final SyncChangeRecorder syncChanges;

	public ActivityService(
			DailyActivityRepository activities,
			ActivityHourlyRepository hourlyRecords,
			ActivitySettingsRepository settings,
			SyncChangeRecorder syncChanges) {
		this.activities = activities;
		this.hourlyRecords = hourlyRecords;
		this.settings = settings;
		this.syncChanges = syncChanges;
	}

	@Transactional(readOnly = true)
	public ActivityDtos.SummaryResponse get(UUID userId, LocalDate date) {
		DailyActivity activity = requireActivity(userId, date);
		return summaryResponse(activity, hourly(userId, date));
	}

	@Transactional(readOnly = true)
	public List<ActivityDtos.SummaryResponse> history(UUID userId, LocalDate from, LocalDate to) {
		validateRange(from, to);
		return activities.findAllByUserIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyAsc(userId, from, to)
				.stream().map(activity -> summaryResponse(activity, List.of())).toList();
	}

	@Transactional
	public ActivityDtos.SummaryResponse upsert(UUID userId, LocalDate date, ActivityDtos.SummaryRequest request) {
		validateMetrics(request);
		Instant syncedAt = request.lastSyncedAt() == null ? Instant.now() : request.lastSyncedAt();
		DailyActivity activity = activities.findByUserIdAndDateKeyAndDeletedAtIsNull(userId, date).orElse(null);
		if (activity == null) {
			activity = new DailyActivity(request.id(), userId, date, request.totalSteps(), request.distanceMeters(),
					request.estimatedCalories(), request.activeMinutes(), request.stepGoal(),
					request.dataSource(), syncedAt);
		} else {
			if (request.expectedVersion() != null && request.expectedVersion() != activity.getVersion()) {
				throw ApiException.conflict("REVISION_CONFLICT", "The activity record has changed; reload it before updating");
			}
			if (syncedAt.isBefore(activity.getLastSyncedAt())) {
				throw ApiException.conflict("STALE_ACTIVITY_UPDATE", "A newer activity summary is already stored for this date");
			}
			activity.update(request.totalSteps(), request.distanceMeters(), request.estimatedCalories(),
					request.activeMinutes(), request.stepGoal(), request.dataSource(), syncedAt);
		}

		activity = activities.saveAndFlush(activity);
		hourlyRecords.deleteForDate(userId, date);
		List<ActivityDtos.HourlyStepRequest> hourly = request.hourlySteps() == null ? List.of() : request.hourlySteps();
		for (ActivityDtos.HourlyStepRequest hour : hourly) {
			hourlyRecords.save(new ActivityHourlyRecord(userId, date,
					Instant.ofEpochMilli(hour.hourStartEpochMillis()), hour.steps()));
		}
		ActivityDtos.SummaryResponse response = summaryResponse(activity, hourly(userId, date));
		syncChanges.record(userId, SyncDtos.EntityType.ACTIVITY_SUMMARY, activity.getId(), activity.getVersion(), response);
		return response;
	}

	@Transactional
	public ActivityDtos.SettingsResponse settings(UUID userId) {
		ActivitySettings value = settings.findByUserIdAndDeletedAtIsNull(userId).orElse(null);
		if (value == null) {
			value = settings.saveAndFlush(new ActivitySettings(userId, 8_000, PreferredSource.AUTOMATIC, false));
			syncChanges.record(userId, SyncDtos.EntityType.ACTIVITY_SETTINGS, value.getId(),
					value.getVersion(), settingsResponse(value));
		}
		return settingsResponse(value);
	}

	@Transactional
	public ActivityDtos.SettingsResponse updateSettings(UUID userId, ActivityDtos.SettingsRequest request) {
		return updateSettings(userId, null, request);
	}

	@Transactional
	public ActivityDtos.SettingsResponse updateSettings(UUID userId, UUID settingsId,
			ActivityDtos.SettingsRequest request) {
		ActivitySettings current = settings.findByUserIdAndDeletedAtIsNull(userId).orElse(null);
		if (current == null) {
			current = new ActivitySettings(settingsId, userId, request.dailyStepGoal(), request.preferredDataSource(),
					request.automaticSyncEnabled());
		} else {
			if (request.expectedVersion() != null && request.expectedVersion() != current.getVersion()) {
				throw ApiException.conflict("REVISION_CONFLICT", "Activity settings changed; reload before updating");
			}
			current.update(request.dailyStepGoal(), request.preferredDataSource(), request.automaticSyncEnabled());
		}
		ActivitySettings saved = settings.saveAndFlush(current);
		ActivityDtos.SettingsResponse response = settingsResponse(saved);
		syncChanges.record(userId, SyncDtos.EntityType.ACTIVITY_SETTINGS, saved.getId(), saved.getVersion(), response);
		return response;
	}

	@Transactional
	public void delete(UUID userId, LocalDate date) {
		DailyActivity activity = requireActivity(userId, date);
		activity.softDelete(Instant.now());
		activities.saveAndFlush(activity);
		hourlyRecords.deleteForDate(userId, date);
		syncChanges.recordDelete(userId, SyncDtos.EntityType.ACTIVITY_SUMMARY, activity.getId(), activity.getVersion());
	}

	@Transactional(readOnly = true)
	public ActivityDtos.StatisticsResponse statistics(UUID userId, LocalDate from, LocalDate to) {
		validateRange(from, to);
		List<DailyActivity> values = activities.findAllByUserIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyAsc(
				userId, from, to);
		long total = values.stream().mapToLong(DailyActivity::getTotalSteps).sum();
		long best = values.stream().mapToLong(DailyActivity::getTotalSteps).max().orElse(0);
		DailyActivity bestActivity = values.stream().filter(value -> value.getTotalSteps() == best).findFirst().orElse(null);
		double distance = values.stream().mapToDouble(DailyActivity::getDistanceMeters).sum();
		double calories = values.stream().mapToDouble(DailyActivity::getEstimatedCalories).sum();
		long activeMinutes = values.stream().mapToLong(DailyActivity::getActiveMinutes).sum();
		return new ActivityDtos.StatisticsResponse(from, to, values.size(), total,
				values.isEmpty() ? 0 : (double) total / values.size(), best,
				bestActivity == null ? null : bestActivity.getDateKey(), distance, calories, activeMinutes);
	}

	private DailyActivity requireActivity(UUID userId, LocalDate date) {
		return activities.findByUserIdAndDateKeyAndDeletedAtIsNull(userId, date)
				.orElseThrow(() -> ApiException.notFound("Activity"));
	}

	private List<ActivityDtos.HourlyStepResponse> hourly(UUID userId, LocalDate date) {
		return hourlyRecords.findAllByUserIdAndDateKeyOrderByHourStartAsc(userId, date).stream()
				.map(value -> new ActivityDtos.HourlyStepResponse(value.getHourStart().toEpochMilli(), value.getSteps()))
				.toList();
	}

	private static void validateMetrics(ActivityDtos.SummaryRequest request) {
		if (!Double.isFinite(request.distanceMeters()) || !Double.isFinite(request.estimatedCalories())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ACTIVITY_VALUE", "Distance and calorie estimates must be finite");
		}
		if (request.hourlySteps() != null && request.hourlySteps().size() > 24) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_HOURLY_STEPS", "At most 24 hourly buckets are allowed");
		}
	}

	private static void validateRange(LocalDate from, LocalDate to) {
		if (from.isAfter(to) || from.plusDays(366).isBefore(to)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "Date range must be ordered and no longer than 367 days");
		}
	}

	private static ActivityDtos.SummaryResponse summaryResponse(DailyActivity value,
			List<ActivityDtos.HourlyStepResponse> hourly) {
		return new ActivityDtos.SummaryResponse(value.getId(), value.getDateKey(), value.getTotalSteps(),
				value.getDistanceMeters(), value.getEstimatedCalories(), value.getActiveMinutes(),
				value.getStepGoal(), value.getDataSource(), value.getLastSyncedAt(), value.getCreatedAt(),
				value.getUpdatedAt(), value.getVersion(), hourly);
	}

	private static ActivityDtos.SettingsResponse settingsResponse(ActivitySettings value) {
		return new ActivityDtos.SettingsResponse(value.getId(), value.getDailyStepGoal(),
				value.getPreferredDataSource(), value.isAutomaticSyncEnabled(), value.getUpdatedAt(), value.getVersion());
	}
}
