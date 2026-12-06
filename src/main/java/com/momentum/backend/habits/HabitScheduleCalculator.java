package com.momentum.backend.habits;

import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.momentum.backend.habits.HabitEnums.Frequency;
import com.momentum.backend.habits.HabitEnums.LogStatus;

public final class HabitScheduleCalculator {
	private HabitScheduleCalculator() {
	}

	public record Progress(long planned, long completed, long skipped, long recorded) {
	}

	public static Progress calculate(Habit habit, LocalDate from, LocalDate to, List<HabitLog> logs) {
		if (from.isAfter(to)) return new Progress(0, 0, 0, 0);
		Map<LocalDate, HabitLog> byDate = new HashMap<>();
		logs.forEach(log -> byDate.put(log.getDateKey(), log));

		if (habit.getFrequency() == Frequency.WEEKLY && habit.getScheduleDaysMask() == 0) {
			return calculateFlexibleWeekly(habit, from, to, byDate);
		}

		long planned = 0;
		long completed = 0;
		long skipped = 0;
		long recorded = 0;
		for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
			if (!isScheduled(habit, day)) continue;
			planned++;
			HabitLog log = byDate.get(day);
			if (log == null) continue;
			recorded++;
			if (log.getStatus() == LogStatus.COMPLETED) completed++;
			if (log.getStatus() == LogStatus.SKIPPED) skipped++;
		}
		return new Progress(planned, completed, skipped, recorded);
	}

	private static Progress calculateFlexibleWeekly(
			Habit habit, LocalDate from, LocalDate to, Map<LocalDate, HabitLog> byDate) {
		Map<Integer, List<LocalDate>> eligibleDaysByWeek = new HashMap<>();
		for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
			if (isRestDay(habit, day)) continue;
			eligibleDaysByWeek.computeIfAbsent(weekKey(day), ignored -> new ArrayList<>()).add(day);
		}
		long planned = 0;
		long completed = 0;
		long skipped = 0;
		long recorded = 0;
		for (List<LocalDate> weekDays : eligibleDaysByWeek.values()) {
			int target = (int) Math.min(weekDays.size(), habit.getTargetCountPerWeek());
			planned += target;
			long weekCompleted = weekDays.stream().map(byDate::get).filter(log -> log != null)
					.filter(log -> log.getStatus() == LogStatus.COMPLETED).count();
			long weekSkipped = weekDays.stream().map(byDate::get).filter(log -> log != null)
					.filter(log -> log.getStatus() == LogStatus.SKIPPED).count();
			long weekRecorded = weekDays.stream().map(byDate::get).filter(log -> log != null).count();
			long cappedCompleted = Math.min(weekCompleted, target);
			long cappedSkipped = Math.min(weekSkipped, target - cappedCompleted);
			completed += cappedCompleted;
			skipped += cappedSkipped;
			recorded += Math.min(weekRecorded, target);
		}
		return new Progress(planned, completed, skipped, recorded);
	}

	public static boolean isScheduled(Habit habit, LocalDate date) {
		if (isRestDay(habit, date)) return false;
		if (habit.getFrequency() == Frequency.WEEKLY && habit.getScheduleDaysMask() == 0) return false;
		int mask = habit.getScheduleDaysMask();
		return mask == 0 || (mask & (1 << (date.getDayOfWeek().getValue() - 1))) != 0;
	}

	private static boolean isRestDay(Habit habit, LocalDate date) {
		return (habit.getRestDaysMask() & (1 << (date.getDayOfWeek().getValue() - 1))) != 0;
	}

	private static int weekKey(LocalDate date) {
		WeekFields iso = WeekFields.ISO;
		return date.get(iso.weekBasedYear()) * 100 + date.get(iso.weekOfWeekBasedYear());
	}
}
