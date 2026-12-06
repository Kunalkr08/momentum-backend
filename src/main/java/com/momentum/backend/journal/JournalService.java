package com.momentum.backend.journal;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.sync.SyncChangeRecorder;
import com.momentum.backend.sync.SyncDtos;

@Service
public class JournalService {
	private final DailyJournalRepository entries;
	private final SyncChangeRecorder syncChanges;

	public JournalService(DailyJournalRepository entries, SyncChangeRecorder syncChanges) {
		this.entries = entries;
		this.syncChanges = syncChanges;
	}

	@Transactional(readOnly = true)
	public List<JournalDtos.JournalResponse> list(UUID userId, LocalDate from, LocalDate to) {
		validateRange(from, to);
		return entries.findAllByUserIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyDesc(userId, from, to)
				.stream().map(JournalService::response).toList();
	}

	@Transactional(readOnly = true)
	public JournalDtos.JournalResponse get(UUID userId, LocalDate date) {
		return entries.findByUserIdAndDateKeyAndDeletedAtIsNull(userId, date)
				.map(JournalService::response)
				.orElseThrow(() -> ApiException.notFound("Journal entry"));
	}

	@Transactional
	public JournalDtos.JournalResponse save(UUID userId, LocalDate date, JournalDtos.JournalRequest request) {
		if (!date.equals(request.dateKey())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "DATE_MISMATCH", "Path date must match request dateKey");
		}
		DailyJournal entry = entries.findByUserIdAndDateKeyAndDeletedAtIsNull(userId, date).orElse(null);
		if (entry == null) {
			entry = new DailyJournal(request.id(), userId, date, request.mood(), request.body());
		} else {
			if (request.expectedVersion() != null && request.expectedVersion() != entry.getVersion()) {
				throw ApiException.conflict("REVISION_CONFLICT", "The journal entry has changed; reload it before updating");
			}
			entry.update(request.mood(), request.body());
		}
		DailyJournal saved = entries.saveAndFlush(entry);
		JournalDtos.JournalResponse response = response(saved);
		syncChanges.record(userId, SyncDtos.EntityType.JOURNAL, saved.getId(), saved.getVersion(), response);
		return response;
	}

	@Transactional
	public void delete(UUID userId, LocalDate date) {
		DailyJournal entry = entries.findByUserIdAndDateKeyAndDeletedAtIsNull(userId, date)
				.orElseThrow(() -> ApiException.notFound("Journal entry"));
		entry.softDelete(Instant.now());
		entries.saveAndFlush(entry);
		syncChanges.recordDelete(userId, SyncDtos.EntityType.JOURNAL, entry.getId(), entry.getVersion());
	}

	private static void validateRange(LocalDate from, LocalDate to) {
		if (from.isAfter(to) || from.plusDays(366).isBefore(to)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "Date range must be ordered and no longer than 367 days");
		}
	}

	private static JournalDtos.JournalResponse response(DailyJournal entry) {
		return new JournalDtos.JournalResponse(entry.getId(), entry.getDateKey(), entry.getMood(), entry.getBody(),
				entry.getCreatedAt(), entry.getUpdatedAt(), entry.getDeletedAt(), entry.getVersion());
	}
}
