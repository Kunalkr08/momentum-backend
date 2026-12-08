package com.momentum.backend.sync;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.persistence.EntityManager;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.momentum.backend.activity.ActivityDtos;
import com.momentum.backend.activity.ActivityService;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.finance.FinanceDtos;
import com.momentum.backend.finance.FinanceService;
import com.momentum.backend.goals.GoalDtos;
import com.momentum.backend.goals.GoalService;
import com.momentum.backend.habits.HabitDtos;
import com.momentum.backend.habits.HabitService;
import com.momentum.backend.journal.JournalDtos;
import com.momentum.backend.journal.JournalService;
import com.momentum.backend.sync.SyncDtos.EntityType;
import com.momentum.backend.sync.SyncDtos.Operation;
import com.momentum.backend.sync.SyncDtos.UploadStatus;

@Service
public class SyncMutationProcessor {
	private final SyncMutationReceiptRepository receipts;
	private final SyncChangeRepository changes;
	private final SyncChangeRecorder changeRecorder;
	private final HabitService habitService;
	private final ActivityService activityService;
	private final FinanceService financeService;
	private final GoalService goalService;
	private final JournalService journalService;
	private final ObjectMapper objectMapper;
	private final EntityManager entityManager;
	private final Validator validator;

	public SyncMutationProcessor(
			SyncMutationReceiptRepository receipts,
			SyncChangeRepository changes,
			SyncChangeRecorder changeRecorder,
			HabitService habitService,
			ActivityService activityService,
			FinanceService financeService,
			GoalService goalService,
			JournalService journalService,
			ObjectMapper objectMapper,
			EntityManager entityManager,
			Validator validator) {
		this.receipts = receipts;
		this.changes = changes;
		this.changeRecorder = changeRecorder;
		this.habitService = habitService;
		this.activityService = activityService;
		this.financeService = financeService;
		this.goalService = goalService;
		this.journalService = journalService;
		this.objectMapper = objectMapper;
		this.entityManager = entityManager;
		this.validator = validator;
	}

	@Transactional(readOnly = true)
	public Optional<SyncMutationReceipt> findReceipt(UUID userId, UUID mutationId) {
		return receipts.findByUserIdAndMutationId(userId, mutationId);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public SyncDtos.UploadResult apply(UUID userId, SyncDtos.MutationRequest mutation, String requestHash) {
		Optional<SyncMutationReceipt> existingReceipt = receipts.findByUserIdAndMutationId(userId, mutation.mutationId());
		if (existingReceipt.isPresent()) {
			SyncMutationReceipt receipt = existingReceipt.get();
			if (!receipt.getRequestHash().equals(requestHash)) {
				throw ApiException.conflict("IDEMPOTENCY_KEY_REUSE", "mutationId was already used for a different request");
			}
			return result(mutation, receipt, true);
		}

		Optional<SyncChange> latest = changes.findFirstByUserIdAndEntityTypeAndEntityIdOrderBySequenceIdDesc(
				userId, mutation.entityType(), mutation.entityId());
		if (!checkRevision(mutation, latest)) {
			long existingVersion = latest.map(SyncChange::getEntityVersion).orElse(0L);
			if (latest.isEmpty()) {
				changeRecorder.recordDelete(userId, mutation.entityType(), mutation.entityId(), existingVersion);
			}
			SyncMutationReceipt receipt = receipts.saveAndFlush(new SyncMutationReceipt(
					userId, mutation, requestHash, UploadStatus.ACCEPTED, existingVersion, null, null));
			return result(mutation, receipt, false);
		}

		Object response;
		if (mutation.operation() == Operation.DELETE) {
			dispatchDelete(userId, mutation);
			response = null;
		} else {
			response = dispatchUpsert(userId, mutation);
		}

		entityManager.flush();
		Long version = changes.findFirstByUserIdAndEntityTypeAndEntityIdOrderBySequenceIdDesc(
				userId, mutation.entityType(), mutation.entityId())
				.map(SyncChange::getEntityVersion)
				.orElseGet(() -> responseVersion(response));
		SyncMutationReceipt receipt = receipts.saveAndFlush(new SyncMutationReceipt(
				userId, mutation, requestHash, UploadStatus.ACCEPTED, version, null, null));
		return result(mutation, receipt, false);
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public SyncDtos.UploadResult reject(
			UUID userId, SyncDtos.MutationRequest mutation, String requestHash, ApiException failure) {
		Optional<SyncMutationReceipt> existing = receipts.findByUserIdAndMutationId(userId, mutation.mutationId());
		if (existing.isPresent()) {
			SyncMutationReceipt receipt = existing.get();
			if (!receipt.getRequestHash().equals(requestHash)) {
				return new SyncDtos.UploadResult(mutation.mutationId(), mutation.entityType(), mutation.entityId(),
						UploadStatus.CONFLICT, receipt.getServerVersion(), "IDEMPOTENCY_KEY_REUSE",
						"mutationId was already used for a different request", true);
			}
			return result(mutation, receipt, true);
		}
		Long serverVersion = changes.findFirstByUserIdAndEntityTypeAndEntityIdOrderBySequenceIdDesc(
				userId, mutation.entityType(), mutation.entityId())
				.map(SyncChange::getEntityVersion).orElse(null);
		UploadStatus status = failure.status() == HttpStatus.CONFLICT
				? UploadStatus.CONFLICT : UploadStatus.REJECTED;
		SyncMutationReceipt receipt = receipts.saveAndFlush(new SyncMutationReceipt(
				userId, mutation, requestHash, status, serverVersion, failure.code(), failure.getMessage()));
		return result(mutation, receipt, false);
	}

	private boolean checkRevision(SyncDtos.MutationRequest mutation, Optional<SyncChange> latest) {
		if (latest.isEmpty()) {
			if (mutation.baseVersion() != null) {
				throw ApiException.conflict("REVISION_CONFLICT", "The server no longer has the referenced revision");
			}
			return mutation.operation() != Operation.DELETE;
		}
		SyncChange current = latest.get();
		if (current.getOperation() == Operation.DELETE) {
			if (mutation.operation() == Operation.DELETE && mutation.baseVersion() != null
					&& mutation.baseVersion() == current.getEntityVersion()) {
				return false;
			}
			throw ApiException.conflict("RECORD_DELETED", "The record has already been deleted on the server");
		}
		if (mutation.baseVersion() == null || mutation.baseVersion() != current.getEntityVersion()) {
			throw ApiException.conflict("REVISION_CONFLICT", "The server record has a different revision");
		}
		return true;
	}

	private Object dispatchUpsert(UUID userId, SyncDtos.MutationRequest mutation) {
		try {
			return switch (mutation.entityType()) {
				case HABIT_CATEGORY -> {
					HabitDtos.CategoryRequest request = decode(mutation, HabitDtos.CategoryRequest.class);
					yield habitService.saveCategory(userId, mutation.baseVersion() == null ? null : mutation.entityId(), request);
				}
				case HABIT -> {
					HabitDtos.HabitRequest request = decode(mutation, HabitDtos.HabitRequest.class);
					yield habitService.saveHabit(userId, mutation.baseVersion() == null ? null : mutation.entityId(), request);
				}
				case HABIT_LOG -> habitService.saveLog(userId, decode(mutation, HabitDtos.HabitLogRequest.class));
				case HABIT_REMINDER -> {
					SyncDtos.ReminderPayload payload = decode(mutation, SyncDtos.ReminderPayload.class);
					HabitDtos.ReminderRequest request = new HabitDtos.ReminderRequest(
							mutation.entityId(), payload.timeMinutes(), payload.daysOfWeekMask(), payload.enabled(),
							mutation.baseVersion());
					yield habitService.saveReminder(userId, payload.habitId(),
							mutation.baseVersion() == null ? null : mutation.entityId(), request);
				}
				case ACTIVITY_SUMMARY -> {
					SyncDtos.ActivityPayload payload = decode(mutation, SyncDtos.ActivityPayload.class);
					ActivityDtos.SummaryRequest request = new ActivityDtos.SummaryRequest(
							mutation.entityId(), payload.totalSteps(), payload.distanceMeters(), payload.estimatedCalories(),
							payload.activeMinutes(), payload.stepGoal(), payload.dataSource(), payload.lastSyncedAt(),
							payload.hourlySteps(), mutation.baseVersion());
					yield activityService.upsert(userId, payload.dateKey(), request);
				}
				case ACTIVITY_SETTINGS ->
						activityService.updateSettings(userId, mutation.entityId(),
								decodeWithoutEntityId(mutation, ActivityDtos.SettingsRequest.class));
				case FINANCE_CATEGORY -> {
					FinanceDtos.CategoryRequest request = decode(mutation, FinanceDtos.CategoryRequest.class);
					yield financeService.saveCategory(userId, mutation.baseVersion() == null ? null : mutation.entityId(), request);
				}
				case TRANSACTION -> {
					FinanceDtos.TransactionRequest request = decode(mutation, FinanceDtos.TransactionRequest.class);
					yield financeService.saveTransaction(userId, mutation.baseVersion() == null ? null : mutation.entityId(), request);
				}
				case BUDGET -> financeService.saveBudget(userId, decode(mutation, FinanceDtos.BudgetRequest.class));
				case GOAL -> {
					GoalDtos.GoalRequest request = decode(mutation, GoalDtos.GoalRequest.class);
					yield goalService.save(userId, mutation.baseVersion() == null ? null : mutation.entityId(), request);
				}
				case JOURNAL -> {
					JournalDtos.JournalRequest request = decode(mutation, JournalDtos.JournalRequest.class);
					yield journalService.save(userId, request.dateKey(), request);
				}
			};
		} catch (ApiException exception) {
			throw exception;
		} catch (JacksonException | IllegalArgumentException exception) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SYNC_PAYLOAD", "Payload does not match the selected entity type");
		}
	}

	private void dispatchDelete(UUID userId, SyncDtos.MutationRequest mutation) {
		JsonNode payload = mutation.payload();
		switch (mutation.entityType()) {
			case HABIT_CATEGORY -> habitService.deleteCategory(userId, mutation.entityId());
			case HABIT -> habitService.deleteHabit(userId, mutation.entityId());
			case HABIT_LOG -> habitService.deleteLog(userId, mutation.entityId());
			case HABIT_REMINDER -> habitService.deleteReminder(userId, requiredUuid(payload, "habitId"), mutation.entityId());
			case ACTIVITY_SUMMARY -> activityService.delete(userId, requiredDate(payload, "dateKey"));
			case ACTIVITY_SETTINGS -> throw new ApiException(
					HttpStatus.BAD_REQUEST, "DELETE_NOT_SUPPORTED", "Activity settings cannot be deleted");
			case FINANCE_CATEGORY -> financeService.deleteCategory(userId, mutation.entityId());
			case TRANSACTION -> financeService.deleteTransaction(userId, mutation.entityId());
			case BUDGET -> financeService.deleteBudget(userId, mutation.entityId());
			case GOAL -> goalService.delete(userId, mutation.entityId());
			case JOURNAL -> journalService.delete(userId, requiredDate(payload, "dateKey"));
		}
	}

	private <T> T decode(SyncDtos.MutationRequest mutation, Class<T> type) {
		return decode(mutation, type, true);
	}

	private <T> T decodeWithoutEntityId(SyncDtos.MutationRequest mutation, Class<T> type) {
		return decode(mutation, type, false);
	}

	private <T> T decode(SyncDtos.MutationRequest mutation, Class<T> type, boolean injectEntityId) {
		if (!mutation.payload().isObject()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SYNC_PAYLOAD", "Payload must be a JSON object");
		}
		ObjectNode node = ((ObjectNode) mutation.payload()).deepCopy();
		if (injectEntityId) node.put("id", mutation.entityId().toString());
		if (mutation.baseVersion() == null) {
			node.remove("expectedVersion");
		} else {
			node.put("expectedVersion", mutation.baseVersion());
		}
		T value = objectMapper.treeToValue(node, type);
		Set<ConstraintViolation<T>> violations = validator.validate(value);
		if (!violations.isEmpty()) {
			String details = violations.stream()
					.map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
					.sorted()
					.collect(java.util.stream.Collectors.joining("; "));
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SYNC_PAYLOAD", details);
		}
		return value;
	}

	private static UUID requiredUuid(JsonNode payload, String field) {
		try {
			return UUID.fromString(payload.required(field).asText());
		} catch (RuntimeException exception) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SYNC_PAYLOAD", field + " must be a UUID");
		}
	}

	private static java.time.LocalDate requiredDate(JsonNode payload, String field) {
		try {
			return java.time.LocalDate.parse(payload.required(field).asText());
		} catch (RuntimeException exception) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SYNC_PAYLOAD", field + " must use yyyy-MM-dd");
		}
	}

	private static long responseVersion(Object response) {
		if (response == null) return 0;
		try {
			return ((Number) response.getClass().getMethod("version").invoke(response)).longValue();
		} catch (ReflectiveOperationException | ClassCastException exception) {
			throw new IllegalStateException("Sync response does not expose a version", exception);
		}
	}

	private static SyncDtos.UploadResult result(
			SyncDtos.MutationRequest mutation, SyncMutationReceipt receipt, boolean replayed) {
		return new SyncDtos.UploadResult(mutation.mutationId(), mutation.entityType(), mutation.entityId(),
				receipt.getStatus(), receipt.getServerVersion(), receipt.getCode(), receipt.getMessage(), replayed);
	}
}
