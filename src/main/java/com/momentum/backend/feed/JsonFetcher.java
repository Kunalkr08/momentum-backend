package com.momentum.backend.feed;

import java.net.URI;
import tools.jackson.databind.JsonNode;

/** Fetches a JSON document from a third-party API. Replaced with a fake in tests. */
public interface JsonFetcher {
	/** Returns the parsed body, or throws {@link FeedUnavailableException} on any failure. */
	JsonNode get(URI uri);
}
