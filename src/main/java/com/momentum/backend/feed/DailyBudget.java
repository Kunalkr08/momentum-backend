package com.momentum.backend.feed;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Counts calls to a metered provider and refuses more than its limit per UTC day. */
final class DailyBudget {
	private final Clock clock;
	private final int limit;
	private LocalDate day;
	private int used;

	DailyBudget(Clock clock, int limit) {
		this.clock = clock;
		this.limit = limit;
	}

	/** Takes one call from today's budget; false when it is spent. */
	synchronized boolean tryAcquire() {
		LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
		if (!today.equals(day)) {
			day = today;
			used = 0;
		}
		if (used >= limit) return false;
		used++;
		return true;
	}

	synchronized int used() {
		return used;
	}
}
