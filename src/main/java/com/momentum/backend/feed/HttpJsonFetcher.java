package com.momentum.backend.feed;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
class HttpJsonFetcher implements JsonFetcher {
	private static final Duration TIMEOUT = Duration.ofSeconds(8);

	private final HttpClient client = HttpClient.newBuilder()
			.connectTimeout(TIMEOUT)
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();
	private final ObjectMapper objectMapper;

	HttpJsonFetcher(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	@Override
	public JsonNode get(URI uri) {
		HttpRequest request = HttpRequest.newBuilder(uri)
				.timeout(TIMEOUT)
				.header("Accept", "application/json")
				.header("User-Agent", "momentum-backend")
				.GET()
				.build();
		try {
			HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() / 100 != 2) {
				// The URI may carry an API key, so only the host is reported.
				throw new FeedUnavailableException(uri.getHost() + " answered " + response.statusCode());
			}
			return objectMapper.readTree(response.body());
		} catch (IOException exception) {
			throw new FeedUnavailableException(uri.getHost() + " could not be reached", exception);
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw new FeedUnavailableException(uri.getHost() + " request was interrupted", exception);
		} catch (RuntimeException exception) {
			if (exception instanceof FeedUnavailableException) throw exception;
			throw new FeedUnavailableException(uri.getHost() + " sent an unreadable answer", exception);
		}
	}
}
