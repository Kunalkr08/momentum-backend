package com.momentum.backend.journal;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class JournalDtos {
	private JournalDtos() {
	}

	public record JournalRequest(
			UUID id,
			@NotNull LocalDate dateKey,
			@Min(1) @Max(5) Integer mood,
			@NotNull @Size(max = 20_000) String body,
			Long expectedVersion) {
	}

	public record JournalResponse(
			UUID id, LocalDate dateKey, Integer mood, String body,
			Instant createdAt, Instant updatedAt, Instant deletedAt, long version) {
	}
}
