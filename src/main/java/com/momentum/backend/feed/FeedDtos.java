package com.momentum.backend.feed;

import java.time.Instant;
import java.util.List;

public final class FeedDtos {
	private FeedDtos() {
	}

	/** Weather now plus today's high and air quality, for one location. */
	public record BriefResponse(
			double latitude,
			double longitude,
			Double temperatureC,
			Double highC,
			Integer weatherCode,
			String condition,
			Boolean isDay,
			Integer airQualityIndex,
			String airQualityLabel,
			Instant fetchedAt) {
	}

	/** One headline. The app shows the title and opens [url] on the publisher's site; no article body is kept. */
	public record NewsArticle(
			String id,
			String title,
			String source,
			String url,
			String imageUrl,
			String topic,
			Instant publishedAt) {
	}

	public record NewsResponse(String topic, List<NewsArticle> articles, Instant fetchedAt) {
	}

	public record TeamScore(String name, String shortName, String score, String detail) {
	}

	public record LiveMatch(
			String id,
			String sport,
			String title,
			String status,
			List<TeamScore> teams) {
	}

	/** Matches in play for the followed teams; empty when none is live. */
	public record LiveScoresResponse(List<LiveMatch> matches, Instant fetchedAt) {
	}
}
