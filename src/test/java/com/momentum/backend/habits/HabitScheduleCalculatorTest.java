package com.momentum.backend.habits;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import com.momentum.backend.habits.HabitEnums.Frequency;
import com.momentum.backend.habits.HabitEnums.HabitStatus;
import com.momentum.backend.habits.HabitEnums.LogStatus;
import com.momentum.backend.habits.HabitEnums.TrackingType;

class HabitScheduleCalculatorTest {
	@Test
	void restDaysAreExcludedEvenWhenTheyHaveACompletionLog() {
		LocalDate monday = LocalDate.of(2025, 1, 6);
		Habit habit = habit(Frequency.DAILY, 0, 1, 1);
		HabitLog completion = new HabitLog(null, userId(), habit.getId(), monday, 1, 1,
				"", LogStatus.COMPLETED, null, null, null, Instant.now());

		HabitScheduleCalculator.Progress progress = HabitScheduleCalculator.calculate(
				habit, monday, monday, List.of(completion));

		assertEquals(0, progress.planned());
		assertEquals(0, progress.completed());
		assertEquals(0, progress.recorded());
	}

	@Test
	void flexibleWeeklyTargetsRemainSeparateAcrossIsoYearBoundary() {
		LocalDate from = LocalDate.of(2025, 12, 28);
		LocalDate to = LocalDate.of(2026, 1, 4);
		Habit habit = habit(Frequency.WEEKLY, 0, 0, 2);
		List<HabitLog> completions = List.of(
				log(habit, LocalDate.of(2025, 12, 28)),
				log(habit, LocalDate.of(2025, 12, 29)),
				log(habit, LocalDate.of(2025, 12, 30)),
				log(habit, LocalDate.of(2026, 1, 1)),
				log(habit, LocalDate.of(2026, 1, 3)));

		HabitScheduleCalculator.Progress progress =
				HabitScheduleCalculator.calculate(habit, from, to, completions);

		assertEquals(3, progress.planned());
		assertEquals(3, progress.completed());
	}

	private static Habit habit(Frequency frequency, int daysMask, int restMask, int weeklyTarget) {
		return new Habit(null, userId(), "Test habit", "", null, "check", "#A8F0BC",
				TrackingType.BOOLEAN, 1, "", frequency, daysMask, weeklyTarget,
				restMask, HabitStatus.ACTIVE, "UTC");
	}

	private static HabitLog log(Habit habit, LocalDate day) {
		return new HabitLog(null, userId(), habit.getId(), day, 1, 1, "",
				LogStatus.COMPLETED, null, null, null, Instant.now());
	}

	private static UUID userId() {
		return UUID.fromString("00000000-0000-0000-0000-000000000001");
	}
}
