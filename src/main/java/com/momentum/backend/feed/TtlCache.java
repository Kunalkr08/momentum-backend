package com.momentum.backend.feed;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** A small in-memory cache whose entries expire after a time-to-live; expired values stay readable as a fallback. */
final class TtlCache<K, V> {
	private record Entry<V>(V value, Instant expiresAt) {
	}

	private final Map<K, Entry<V>> entries = new ConcurrentHashMap<>();
	private final Clock clock;
	private final int maxEntries;

	TtlCache(Clock clock, int maxEntries) {
		this.clock = clock;
		this.maxEntries = maxEntries;
	}

	/** The value if it has not expired yet. */
	Optional<V> fresh(K key) {
		Entry<V> entry = entries.get(key);
		if (entry == null || !clock.instant().isBefore(entry.expiresAt())) return Optional.empty();
		return Optional.of(entry.value());
	}

	/** The last value stored, expired or not. */
	Optional<V> any(K key) {
		return Optional.ofNullable(entries.get(key)).map(Entry::value);
	}

	void put(K key, V value, Duration ttl) {
		if (entries.size() >= maxEntries && !entries.containsKey(key)) evictExpiredOrOldest();
		entries.put(key, new Entry<>(value, clock.instant().plus(ttl)));
	}

	private void evictExpiredOrOldest() {
		Instant now = clock.instant();
		entries.values().removeIf(entry -> !now.isBefore(entry.expiresAt()));
		if (entries.size() < maxEntries) return;
		K oldest = null;
		Instant oldestExpiry = null;
		for (Iterator<Map.Entry<K, Entry<V>>> it = entries.entrySet().iterator(); it.hasNext();) {
			Map.Entry<K, Entry<V>> candidate = it.next();
			if (oldestExpiry == null || candidate.getValue().expiresAt().isBefore(oldestExpiry)) {
				oldest = candidate.getKey();
				oldestExpiry = candidate.getValue().expiresAt();
			}
		}
		if (oldest != null) entries.remove(oldest);
	}
}
