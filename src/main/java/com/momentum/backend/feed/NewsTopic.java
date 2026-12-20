package com.momentum.backend.feed;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum NewsTopic {
	FOR_YOU("for_you"),
	TECH("tech"),
	CRICKET("cricket"),
	FOOTBALL("football"),
	F1("f1");

	private final String key;

	NewsTopic(String key) {
		this.key = key;
	}

	public String key() {
		return key;
	}

	public static Optional<NewsTopic> fromKey(String value) {
		if (value == null) return Optional.empty();
		String normalized = value.trim().toLowerCase(Locale.ROOT).replace('-', '_');
		return Arrays.stream(values()).filter(topic -> topic.key.equals(normalized)).findFirst();
	}
}
