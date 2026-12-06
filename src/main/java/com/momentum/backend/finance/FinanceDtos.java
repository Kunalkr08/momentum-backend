package com.momentum.backend.finance;

import java.time.Instant;
import java.util.UUID;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import com.momentum.backend.finance.FinanceEnums.TransactionType;

public final class FinanceDtos {
	private FinanceDtos() {
	}

	public record CategoryRequest(
			UUID id,
			@NotBlank @Size(max = 80) String name,
			@NotBlank @Size(max = 80) String iconName,
			@NotBlank @Size(max = 9) String colorHex,
			@Min(0) int sortOrder,
			@NotNull TransactionType transactionType,
			boolean isCustom,
			Long expectedVersion) {
	}

	public record CategoryResponse(
			UUID id, String name, String iconName, String colorHex, int sortOrder,
			TransactionType transactionType, boolean isCustom, Instant createdAt, Instant updatedAt, long version) {
	}

	public record TransactionRequest(
			UUID id,
			@Positive long amountMinor,
			@NotNull TransactionType type,
			UUID categoryId,
			@NotBlank @Size(max = 160) String merchant,
			@Positive long dateTimeEpochMillis,
			@NotBlank @Size(max = 64) String paymentMethod,
			boolean isRecurring,
			@NotNull @Size(max = 4000) String note,
			Long expectedVersion) {
	}

	public record TransactionResponse(
			UUID id, long amountMinor, TransactionType type, UUID categoryId, String merchant,
			long dateTimeEpochMillis, String paymentMethod, boolean isRecurring, String note,
			String currencyCode, Instant createdAt, Instant updatedAt, Instant deletedAt, long version) {
	}

	public record BudgetRequest(
			UUID id,
			@NotNull UUID categoryId,
			@NotBlank @Pattern(regexp = "\\d{4}-(0[1-9]|1[0-2])") String monthKey,
			@PositiveOrZero long limitMinor,
			@Min(1) @Max(100) int warningPercent,
			Long expectedVersion) {
	}

	public record BudgetResponse(
			UUID id, UUID categoryId, String monthKey, long limitMinor, int warningPercent,
			Instant createdAt, Instant updatedAt, long version) {
	}
}
