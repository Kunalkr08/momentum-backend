package com.momentum.backend.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

public final class AnalyticsDtos {
	private AnalyticsDtos() {
	}

	public record HabitMetrics(
			long plannedSessions,
			long completedSessions,
			long skippedSessions,
			long missedSessions,
			double completionPercent) {
	}

	public record ActivityMetrics(
			int daysWithData,
			long totalSteps,
			double averageSteps,
			long personalRecordSteps,
			LocalDate personalRecordDate,
			double distanceMetersEstimate,
			double caloriesEstimate,
			long activeMinutes) {
	}

	public record FinanceMetrics(
			String currencyCode,
			BigDecimal incomeInr,
			BigDecimal expenseInr,
			BigDecimal netInr,
			Map<UUID, BigDecimal> expensesByCategoryInr) {
	}

	public record Overview(
			LocalDate fromDateKey,
			LocalDate toDateKey,
			String timeZoneId,
			HabitMetrics habits,
			ActivityMetrics activity,
			FinanceMetrics finance) {
	}
}
