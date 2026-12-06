package com.momentum.backend.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.habits.HabitService;
import com.momentum.backend.activity.ActivityService;
import com.momentum.backend.finance.FinanceService;
import com.momentum.backend.goals.GoalService;
import com.momentum.backend.journal.JournalService;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.JsonNodeFactory;

class SyncMutationProcessorTest {
	private final SyncMutationReceiptRepository receipts = mock(SyncMutationReceiptRepository.class);
	private final SyncChangeRepository changes = mock(SyncChangeRepository.class);
	private final SyncChangeRecorder changeRecorder = mock(SyncChangeRecorder.class);
	private final HabitService habitService = mock(HabitService.class);
	private final ActivityService activityService = mock(ActivityService.class);
	private final FinanceService financeService = mock(FinanceService.class);
	private final GoalService goalService = mock(GoalService.class);
	private final JournalService journalService = mock(JournalService.class);
	private final EntityManager entityManager = mock(EntityManager.class);
	private final Validator validator = mock(Validator.class);
	private SyncMutationProcessor processor;

	@BeforeEach
	void setUp() {
		processor = new SyncMutationProcessor(receipts, changes, changeRecorder, habitService,
				activityService, financeService, goalService, journalService, new ObjectMapper(),
				entityManager, validator);
	}

	@Test
	void retryWithSameMutationAndRequestReturnsStoredResultWithoutApplyingAgain() {
		UUID userId = UUID.randomUUID();
		SyncDtos.MutationRequest mutation = mutation();
		SyncMutationReceipt receipt = new SyncMutationReceipt(
				userId, mutation, "stable-hash", SyncDtos.UploadStatus.ACCEPTED, 4L, null, null);
		when(receipts.findByUserIdAndMutationId(userId, mutation.mutationId()))
				.thenReturn(Optional.of(receipt));

		SyncDtos.UploadResult result = processor.apply(userId, mutation, "stable-hash");

		assertEquals(SyncDtos.UploadStatus.ACCEPTED, result.status());
		assertEquals(4L, result.serverVersion());
		assertEquals(true, result.replayed());
		verifyNoInteractions(changes, changeRecorder, habitService, activityService,
				financeService, goalService, journalService, entityManager, validator);
	}

	@Test
	void reusingMutationIdForDifferentRequestConflicts() {
		UUID userId = UUID.randomUUID();
		SyncDtos.MutationRequest mutation = mutation();
		SyncMutationReceipt receipt = new SyncMutationReceipt(
				userId, mutation, "original-hash", SyncDtos.UploadStatus.ACCEPTED, 4L, null, null);
		when(receipts.findByUserIdAndMutationId(userId, mutation.mutationId()))
				.thenReturn(Optional.of(receipt));

		ApiException exception = assertThrows(ApiException.class,
				() -> processor.apply(userId, mutation, "different-hash"));

		assertEquals("IDEMPOTENCY_KEY_REUSE", exception.code());
		verify(receipts).findByUserIdAndMutationId(userId, mutation.mutationId());
		verifyNoInteractions(changes, changeRecorder, habitService, activityService,
				financeService, goalService, journalService, entityManager, validator);
	}

	private static SyncDtos.MutationRequest mutation() {
		return new SyncDtos.MutationRequest(UUID.randomUUID(), SyncDtos.EntityType.HABIT,
				UUID.randomUUID(), SyncDtos.Operation.UPSERT, null, JsonNodeFactory.instance.objectNode());
	}
}
