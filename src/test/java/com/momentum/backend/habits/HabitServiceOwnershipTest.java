package com.momentum.backend.habits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.sync.SyncChangeRecorder;

class HabitServiceOwnershipTest {
	@Test
	void habitLookupUsesAuthenticatedOwnerAndHidesOtherUsersRecords() {
		HabitRepository habits = mock(HabitRepository.class);
		HabitService service = new HabitService(
				habits, mock(HabitCategoryRepository.class), mock(HabitLogRepository.class),
				mock(HabitReminderRepository.class), mock(SyncChangeRecorder.class));
		UUID requesterId = UUID.randomUUID();
		UUID recordId = UUID.randomUUID();
		when(habits.findByIdAndUserIdAndDeletedAtIsNull(recordId, requesterId)).thenReturn(Optional.empty());

		ApiException exception = assertThrows(ApiException.class, () -> service.habit(requesterId, recordId));

		assertEquals("NOT_FOUND", exception.code());
		verify(habits).findByIdAndUserIdAndDeletedAtIsNull(recordId, requesterId);
	}
}
