package com.momentum.backend.analytics;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.momentum.backend.activity.DailyActivity;
import com.momentum.backend.activity.DailyActivityRepository;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.finance.FinanceTransaction;
import com.momentum.backend.finance.FinanceTransactionRepository;
import com.momentum.backend.finance.FinanceEnums.TransactionType;
import com.momentum.backend.habits.Habit;
import com.momentum.backend.habits.HabitLog;
import com.momentum.backend.habits.HabitLogRepository;
import com.momentum.backend.habits.HabitRepository;
import com.momentum.backend.habits.HabitScheduleCalculator;
import com.momentum.backend.habits.HabitEnums.HabitStatus;

@Service
public class AnalyticsService {
	private final HabitRepository habits;
	private final HabitLogRepository logs;
	private final DailyActivityRepository activities;
	private final FinanceTransactionRepository transactions;

	public AnalyticsService(HabitRepository habits, HabitLogRepository logs,
			DailyActivityRepository activities, FinanceTransactionRepository transactions) {
		this.habits = habits;
		this.logs = logs;
		this.activities = activities;
		this.transactions = transactions;
	}

	@Transactional(readOnly = true)
	public AnalyticsDtos.Overview overview(UUID userId, LocalDate from, LocalDate to, String timeZoneId) {
		validateRange(from, to);
		ZoneId zone;
		try {
			zone = ZoneId.of(timeZoneId);
		} catch (RuntimeException exception) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TIME_ZONE", "timeZoneId must be a valid IANA zone");
		}

		List<HabitLog> periodLogs = logs.findAllByUserIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyAsc(
				userId, from, to);
		long planned = 0;
		long completed = 0;
		long skipped = 0;
		long recorded = 0;
		for (Habit habit : habits.findAllByUserIdAndDeletedAtIsNullAndStatusOrderByCreatedAtDesc(
				userId, HabitStatus.ACTIVE)) {
			List<HabitLog> habitLogs = periodLogs.stream()
					.filter(log -> log.getHabitId().equals(habit.getId())).toList();
			HabitScheduleCalculator.Progress progress = HabitScheduleCalculator.calculate(habit, from, to, habitLogs);
			planned += progress.planned();
			completed += progress.completed();
			skipped += progress.skipped();
			recorded += progress.recorded();
		}
		long missed = Math.max(0, planned - recorded);
		AnalyticsDtos.HabitMetrics habitMetrics = new AnalyticsDtos.HabitMetrics(
				planned, completed, skipped, missed, planned == 0 ? 0 : (100.0 * completed / planned));

		List<DailyActivity> activityRows = activities
				.findAllByUserIdAndDateKeyBetweenAndDeletedAtIsNullOrderByDateKeyAsc(userId, from, to);
		long totalSteps = activityRows.stream().mapToLong(DailyActivity::getTotalSteps).sum();
		DailyActivity record = activityRows.stream()
				.max(java.util.Comparator.comparingLong(DailyActivity::getTotalSteps)).orElse(null);
		AnalyticsDtos.ActivityMetrics activityMetrics = new AnalyticsDtos.ActivityMetrics(
				activityRows.size(), totalSteps,
				activityRows.isEmpty() ? 0 : (double) totalSteps / activityRows.size(),
				record == null ? 0 : record.getTotalSteps(), record == null ? null : record.getDateKey(),
				activityRows.stream().mapToDouble(DailyActivity::getDistanceMeters).sum(),
				activityRows.stream().mapToDouble(DailyActivity::getEstimatedCalories).sum(),
				activityRows.stream().mapToLong(DailyActivity::getActiveMinutes).sum());

		Instant fromInstant = from.atStartOfDay(zone).toInstant();
		Instant toExclusive = to.plusDays(1).atStartOfDay(zone).toInstant();
		// Payments the user hid from totals (e.g. transfers between own accounts) are left out.
		List<FinanceTransaction> income = transactions.search(userId, fromInstant, toExclusive,
				TransactionType.INCOME, null, "").stream().filter(t -> !t.isHiddenFromTotals()).toList();
		List<FinanceTransaction> expenses = transactions.search(userId, fromInstant, toExclusive,
				TransactionType.EXPENSE, null, "").stream().filter(t -> !t.isHiddenFromTotals()).toList();
		BigDecimal incomeTotal = sum(income);
		BigDecimal expenseTotal = sum(expenses);
		Map<UUID, BigDecimal> expensesByCategory = new HashMap<>();
		expenses.forEach(transaction -> {
			if (transaction.getCategoryId() != null) {
				expensesByCategory.merge(transaction.getCategoryId(), transaction.getAmountInr(), BigDecimal::add);
			}
		});
		AnalyticsDtos.FinanceMetrics financeMetrics = new AnalyticsDtos.FinanceMetrics(
				"INR", incomeTotal, expenseTotal, incomeTotal.subtract(expenseTotal), Map.copyOf(expensesByCategory));
		return new AnalyticsDtos.Overview(from, to, zone.getId(), habitMetrics, activityMetrics, financeMetrics);
	}

	private static BigDecimal sum(List<FinanceTransaction> values) {
		return values.stream().map(FinanceTransaction::getAmountInr).reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private static void validateRange(LocalDate from, LocalDate to) {
		if (from.isAfter(to) || from.plusDays(366).isBefore(to)) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "Date range must be ordered and no longer than 367 days");
		}
	}
}
