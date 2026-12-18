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
import com.momentum.backend.finance.FinanceEnums.TransactionSource;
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
			Long expectedVersion,
			// Optional, so older app versions that only send hand-entered payments keep working.
			TransactionSource source,
			@Size(max = 160) String smsDedupeKey,
			@Size(max = 160) String customTitle,
			Boolean hiddenFromTotals,
			@Size(max = 80) String bankName,
			@Pattern(regexp = "\\d{3,4}") String accountLast4,
			@Size(max = 160) String counterparty,
			@Size(max = 64) String referenceNumber,
			@Size(max = 32) String smsSender) {

		public TransactionRequest(UUID id, long amountMinor, TransactionType type, UUID categoryId, String merchant,
				long dateTimeEpochMillis, String paymentMethod, boolean isRecurring, String note, Long expectedVersion) {
			this(id, amountMinor, type, categoryId, merchant, dateTimeEpochMillis, paymentMethod, isRecurring, note,
					expectedVersion, null, null, null, null, null, null, null, null, null);
		}

		public TransactionSource sourceOrManual() {
			return source == null ? TransactionSource.MANUAL : source;
		}
	}

	public record TransactionResponse(
			UUID id, long amountMinor, TransactionType type, UUID categoryId, String merchant,
			long dateTimeEpochMillis, String paymentMethod, boolean isRecurring, String note,
			String currencyCode, Instant createdAt, Instant updatedAt, Instant deletedAt, long version,
			TransactionSource source, String smsDedupeKey, String customTitle, boolean hiddenFromTotals,
			String bankName, String accountLast4, String counterparty, String referenceNumber, String smsSender) {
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
