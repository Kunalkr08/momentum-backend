package com.momentum.backend.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.momentum.backend.activity.ActivityEnums.DataSource;
import com.momentum.backend.activity.ActivityEnums.PreferredSource;
import com.momentum.backend.sync.SyncChangeRecorder;
import com.momentum.backend.sync.SyncDtos;

@ExtendWith(MockitoExtension.class)
class ActivityServiceTest {
	@Mock
	private DailyActivityRepository activities;
	@Mock
	private ActivityHourlyRepository hourlyRecords;
	@Mock
	private ActivitySettingsRepository settings;
	@Mock
	private SyncChangeRecorder syncChanges;

	@Test
	void changingSourceReplacesDailyTotalInsteadOfAddingCounts() {
		UUID userId = UUID.randomUUID();
		LocalDate date = LocalDate.of(2025, 11, 3);
		Instant oldSync = Instant.parse("2025-11-03T08:00:00Z");
		DailyActivity existing = new DailyActivity(UUID.randomUUID(), userId, date, 4_000,
				3_000, 160, 40, 8_000, DataSource.HEALTH_CONNECT, oldSync);
		when(activities.findByUserIdAndDateKeyAndDeletedAtIsNull(userId, date))
				.thenReturn(Optional.of(existing));
		when(activities.saveAndFlush(any(DailyActivity.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
		when(hourlyRecords.findAllByUserIdAndDateKeyOrderByHourStartAsc(userId, date))
				.thenReturn(java.util.List.of());

		ActivityService service = new ActivityService(activities, hourlyRecords, settings, syncChanges);
		ActivityDtos.SummaryResponse result = service.upsert(userId, date,
				new ActivityDtos.SummaryRequest(null, 5_200, 3_900, 208, 52, 8_000,
						DataSource.PHONE_SENSOR, oldSync.plusSeconds(60), java.util.List.of(), null));

		assertEquals(5_200, result.totalSteps());
		assertEquals(DataSource.PHONE_SENSOR, result.dataSource());
		verify(hourlyRecords).deleteForDate(eq(userId), eq(date));
		verify(syncChanges).record(eq(userId), eq(SyncDtos.EntityType.ACTIVITY_SUMMARY),
				eq(existing.getId()), eq(existing.getVersion()), any(ActivityDtos.SummaryResponse.class));
	}
}
