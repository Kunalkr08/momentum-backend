package com.momentum.backend.finance;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.finance.FinanceEnums.TransactionType;
import com.momentum.backend.sync.SyncChangeRecorder;
import com.momentum.backend.sync.SyncDtos;

@Service
public class FinanceService {
	private static final long MAX_RANGE_DAYS = 366;
	private final FinanceCategoryRepository categories;
	private final FinanceTransactionRepository transactions;
	private final FinanceBudgetRepository budgets;
	private final SyncChangeRecorder syncChanges;

	public FinanceService(
			FinanceCategoryRepository categories,
			FinanceTransactionRepository transactions,
			FinanceBudgetRepository budgets,
			SyncChangeRecorder syncChanges) {
		this.categories = categories;
		this.transactions = transactions;
		this.budgets = budgets;
		this.syncChanges = syncChanges;
	}

	@Transactional(readOnly = true)
	public List<FinanceDtos.CategoryResponse> categories(UUID userId) {
		return categories.findAllByUserIdAndDeletedAtIsNullOrderByTransactionTypeAscSortOrderAscNameAsc(userId)
				.stream().map(FinanceService::categoryResponse).toList();
	}

	@Transactional
	public FinanceDtos.CategoryResponse saveCategory(UUID userId, UUID categoryId, FinanceDtos.CategoryRequest request) {
		FinanceCategory category;
		if (categoryId == null) {
			category = new FinanceCategory(request.id(), userId, request.name().strip(), request.iconName(),
					request.colorHex(), request.sortOrder(), request.transactionType(), request.isCustom());
		} else {
			category = categories.findByIdAndUserIdAndDeletedAtIsNull(categoryId, userId)
					.orElseThrow(() -> ApiException.notFound("Finance category"));
			checkVersion(category.getVersion(), request.expectedVersion());
			category.update(request.name().strip(), request.iconName(), request.colorHex(), request.sortOrder(),
					request.transactionType(), request.isCustom());
		}
		FinanceCategory saved = categories.saveAndFlush(category);
		FinanceDtos.CategoryResponse response = categoryResponse(saved);
		syncChanges.record(userId, SyncDtos.EntityType.FINANCE_CATEGORY, saved.getId(), saved.getVersion(), response);
		return response;
	}

	@Transactional
	public void deleteCategory(UUID userId, UUID categoryId) {
		FinanceCategory category = categories.findByIdAndUserIdAndDeletedAtIsNull(categoryId, userId)
				.orElseThrow(() -> ApiException.notFound("Finance category"));
		category.softDelete(Instant.now());
		categories.saveAndFlush(category);
		syncChanges.recordDelete(userId, SyncDtos.EntityType.FINANCE_CATEGORY, categoryId, category.getVersion());
	}

	@Transactional(readOnly = true)
	public List<FinanceDtos.TransactionResponse> transactions(
			UUID userId, long fromMillis, long toMillis, String search,
			TransactionType type, UUID categoryId) {
		validateRange(fromMillis, toMillis);
		if (categoryId != null) {
			requireCategory(userId, categoryId);
		}
		return transactions.search(userId, Instant.ofEpochMilli(fromMillis), Instant.ofEpochMilli(toMillis),
				type, categoryId, search == null ? "" : search.strip())
				.stream().map(FinanceService::transactionResponse).toList();
	}

	@Transactional
	public FinanceDtos.TransactionResponse saveTransaction(
			UUID userId, UUID transactionId, FinanceDtos.TransactionRequest request) {
		FinanceCategory category = request.categoryId() == null ? null : requireCategory(userId, request.categoryId());
		if (category != null && category.getTransactionType() != request.type()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "CATEGORY_TYPE_MISMATCH",
					"Transaction type must match its category type");
		}
		String dedupeKey = validateSmsDetails(request);
		BigDecimal amount = BigDecimal.valueOf(request.amountMinor(), 2);
		FinanceTransaction transaction;
		if (transactionId == null) {
			rejectDuplicateSms(userId, dedupeKey, request.id());
			transaction = new FinanceTransaction(request.id(), userId, amount, request.type(),
					request.categoryId(), request.merchant().strip(), Instant.ofEpochMilli(request.dateTimeEpochMillis()),
					request.paymentMethod().strip(), request.isRecurring(), request.note(), "INR");
		} else {
			transaction = transactions.findByIdAndUserIdAndDeletedAtIsNull(transactionId, userId)
					.orElseThrow(() -> ApiException.notFound("Transaction"));
			checkVersion(transaction.getVersion(), request.expectedVersion());
			rejectDuplicateSms(userId, dedupeKey, transactionId);
			transaction.update(amount, request.type(), request.categoryId(), request.merchant().strip(),
					Instant.ofEpochMilli(request.dateTimeEpochMillis()), request.paymentMethod().strip(),
					request.isRecurring(), request.note(), transaction.getCurrencyCode());
		}
		transaction.updateDetails(request.sourceOrManual(), dedupeKey, blankToNull(request.customTitle()),
				Boolean.TRUE.equals(request.hiddenFromTotals()), blankToNull(request.bankName()),
				blankToNull(request.accountLast4()), blankToNull(request.counterparty()),
				blankToNull(request.referenceNumber()), blankToNull(request.smsSender()));
		FinanceTransaction saved = transactions.saveAndFlush(transaction);
		FinanceDtos.TransactionResponse response = transactionResponse(saved);
		syncChanges.record(userId, SyncDtos.EntityType.TRANSACTION, saved.getId(), saved.getVersion(), response);
		return response;
	}

	@Transactional
	public void deleteTransaction(UUID userId, UUID transactionId) {
		FinanceTransaction transaction = transactions.findByIdAndUserIdAndDeletedAtIsNull(transactionId, userId)
				.orElseThrow(() -> ApiException.notFound("Transaction"));
		transaction.softDelete(Instant.now());
		transactions.saveAndFlush(transaction);
		syncChanges.recordDelete(userId, SyncDtos.EntityType.TRANSACTION, transactionId, transaction.getVersion());
	}

	@Transactional(readOnly = true)
	public List<FinanceDtos.BudgetResponse> budgets(UUID userId, String monthKey) {
		validateMonth(monthKey);
		return budgets.findAllByUserIdAndMonthKeyAndDeletedAtIsNullOrderByCategoryIdAsc(userId, monthKey)
				.stream().map(FinanceService::budgetResponse).toList();
	}

	@Transactional
	public FinanceDtos.BudgetResponse saveBudget(UUID userId, FinanceDtos.BudgetRequest request) {
		FinanceCategory category = requireCategory(userId, request.categoryId());
		if (category.getTransactionType() != TransactionType.EXPENSE) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "BUDGET_CATEGORY_MUST_BE_EXPENSE",
					"Budgets can only be attached to expense categories");
		}
		FinanceBudget budget = budgets.findByUserIdAndCategoryIdAndMonthKeyAndDeletedAtIsNull(
				userId, request.categoryId(), request.monthKey()).orElse(null);
		if (budget == null) {
			budget = new FinanceBudget(request.id(), userId, request.categoryId(), request.monthKey(),
					BigDecimal.valueOf(request.limitMinor(), 2), request.warningPercent());
		} else {
			checkVersion(budget.getVersion(), request.expectedVersion());
			budget.update(request.categoryId(), request.monthKey(),
					BigDecimal.valueOf(request.limitMinor(), 2), request.warningPercent());
		}
		FinanceBudget saved = budgets.saveAndFlush(budget);
		FinanceDtos.BudgetResponse response = budgetResponse(saved);
		syncChanges.record(userId, SyncDtos.EntityType.BUDGET, saved.getId(), saved.getVersion(), response);
		return response;
	}

	@Transactional
	public void deleteBudget(UUID userId, UUID budgetId) {
		FinanceBudget budget = budgets.findByIdAndUserIdAndDeletedAtIsNull(budgetId, userId)
				.orElseThrow(() -> ApiException.notFound("Budget"));
		budget.softDelete(Instant.now());
		budgets.saveAndFlush(budget);
		syncChanges.recordDelete(userId, SyncDtos.EntityType.BUDGET, budgetId, budget.getVersion());
	}

	private FinanceCategory requireCategory(UUID userId, UUID id) {
		return categories.findByIdAndUserIdAndDeletedAtIsNull(id, userId)
				.orElseThrow(() -> ApiException.notFound("Finance category"));
	}

	/** SMS payments need their dedupe key; hand-entered ones carry none. Returns the key to store. */
	private static String validateSmsDetails(FinanceDtos.TransactionRequest request) {
		String key = blankToNull(request.smsDedupeKey());
		if (request.sourceOrManual() == FinanceEnums.TransactionSource.SMS && key == null) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "SMS_DEDUPE_KEY_REQUIRED",
					"A payment read from SMS needs its smsDedupeKey");
		}
		return request.sourceOrManual() == FinanceEnums.TransactionSource.SMS ? key : null;
	}

	/** The same bank SMS imported on a second device must not become a second payment. */
	private void rejectDuplicateSms(UUID userId, String dedupeKey, UUID ownId) {
		if (dedupeKey == null) {
			return;
		}
		transactions.findByUserIdAndSmsDedupeKeyAndDeletedAtIsNull(userId, dedupeKey)
				.filter(existing -> !existing.getId().equals(ownId))
				.ifPresent(existing -> {
					throw ApiException.conflict("DUPLICATE_SMS_TRANSACTION",
							"This bank message is already stored as transaction " + existing.getId());
				});
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

	private static void validateRange(long fromMillis, long toMillis) {
		if (fromMillis >= toMillis) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "fromEpochMillis must be before toEpochMillis");
		}
		LocalDate from = Instant.ofEpochMilli(fromMillis).atZone(ZoneOffset.UTC).toLocalDate();
		LocalDate to = Instant.ofEpochMilli(toMillis).atZone(ZoneOffset.UTC).toLocalDate();
		if (from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "Transaction query range cannot exceed 366 days");
		}
	}

	private static void validateMonth(String monthKey) {
		try {
			java.time.YearMonth.parse(monthKey);
		} catch (RuntimeException exception) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MONTH", "monthKey must use yyyy-MM format");
		}
	}

	private static void checkVersion(long current, Long expected) {
		if (expected != null && expected != current) {
			throw ApiException.conflict("REVISION_CONFLICT", "The record has changed; reload it before updating");
		}
	}

	private static FinanceDtos.CategoryResponse categoryResponse(FinanceCategory value) {
		return new FinanceDtos.CategoryResponse(value.getId(), value.getName(), value.getIconName(), value.getColorHex(),
				value.getSortOrder(), value.getTransactionType(), value.isCustom(), value.getCreatedAt(),
				value.getUpdatedAt(), value.getVersion());
	}

	private static FinanceDtos.TransactionResponse transactionResponse(FinanceTransaction value) {
		long minor = value.getAmountInr().movePointRight(2).longValueExact();
		return new FinanceDtos.TransactionResponse(value.getId(), minor, value.getType(), value.getCategoryId(),
				value.getMerchant(), value.getOccurredAt().toEpochMilli(), value.getPaymentMethod(),
				value.isRecurring(), value.getNote(), value.getCurrencyCode(), value.getCreatedAt(),
				value.getUpdatedAt(), value.getDeletedAt(), value.getVersion(), value.getSource(),
				value.getSmsDedupeKey(), value.getCustomTitle(), value.isHiddenFromTotals(), value.getBankName(),
				value.getAccountLast4(), value.getCounterparty(), value.getReferenceNumber(), value.getSmsSender());
	}

	private static FinanceDtos.BudgetResponse budgetResponse(FinanceBudget value) {
		long minor = value.getLimitInr().movePointRight(2).longValueExact();
		return new FinanceDtos.BudgetResponse(value.getId(), value.getCategoryId(), value.getMonthKey(),
				minor, value.getWarningPercent(), value.getCreatedAt(), value.getUpdatedAt(), value.getVersion());
	}
}
