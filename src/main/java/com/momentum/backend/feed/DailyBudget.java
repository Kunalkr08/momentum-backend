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
		return tryAcquire(1, 0);
	}

	/**
	 * Takes [cost] from today's budget only if [keepFree] still remains afterwards, so costly optional
	 * requests cannot starve the regular ones; false (and nothing taken) otherwise.
	 */
	synchronized boolean tryAcquire(int cost, int keepFree) {
		rollOver();
		if (used + cost > limit - keepFree) return false;
		used += cost;
		return true;
	}

	/** Raises today's count to what the provider says was used, e.g. by an earlier run of the server. */
	synchronized void atLeast(int providerUsed) {
		rollOver();
		if (providerUsed > used) used = providerUsed;
	}

	synchronized int used() {
		rollOver();
		return used;
	}

	private void rollOver() {
		LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
		if (!today.equals(day)) {
			day = today;
			used = 0;
		}
	}
}
