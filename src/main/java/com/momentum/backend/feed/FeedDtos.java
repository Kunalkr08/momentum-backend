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

	/**
	 * One headline. [summary] is the short description the news provider itself publishes for the story
	 * (a sentence or two), never the article body; the full story stays on the publisher's site at [url].
	 */
	public record NewsArticle(
			String id,
			String title,
			String source,
			String url,
			String imageUrl,
			String topic,
			Instant publishedAt,
			String summary) {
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

	/**
	 * A match in any state. [state] is "live", "result" or "upcoming"; [followed] marks a match of a
	 * followed team; [startsAt] is when it starts (or started), when the provider says.
	 */
	public record ScoreMatch(
			String id,
			String sport,
			String title,
			String status,
			String state,
			Instant startsAt,
			boolean followed,
			List<TeamScore> teams) {
	}

	/** Live matches, recent results and upcoming fixtures, followed teams first in each list. */
	public record ScoreBoard(List<ScoreMatch> live, List<ScoreMatch> recent, List<ScoreMatch> upcoming) {
		public static final ScoreBoard EMPTY = new ScoreBoard(List.of(), List.of(), List.of());
	}

	public record ScoresResponse(
			List<ScoreMatch> live,
			List<ScoreMatch> recent,
			List<ScoreMatch> upcoming,
			Instant fetchedAt) {
	}
}
