package com.momentum.backend.feed;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Answers by the first registered URL fragment the request contains, and records every request. */
final class FakeFetcher implements JsonFetcher {
	private static final ObjectMapper MAPPER = new ObjectMapper();
	private final Map<String, String> answers = new LinkedHashMap<>();
	final List<URI> requests = new ArrayList<>();
	boolean failing;

	FakeFetcher answer(String urlContains, String json) {
		answers.put(urlContains, json);
		return this;
	}

	@Override
	public synchronized JsonNode get(URI uri) {
		requests.add(uri);
		if (failing) throw new FeedUnavailableException("down");
		for (Map.Entry<String, String> answer : answers.entrySet()) {
			if (uri.toString().contains(answer.getKey())) return MAPPER.readTree(answer.getValue());
		}
		throw new FeedUnavailableException("no answer for " + uri);
	}

	long count(String urlContains) {
		return requests.stream().filter(uri -> uri.toString().contains(urlContains)).count();
	}
}
