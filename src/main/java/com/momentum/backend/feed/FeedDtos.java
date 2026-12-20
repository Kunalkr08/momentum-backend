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

	public record Batter(String name, String dismissal, int runs, int balls, int fours, int sixes, Double strikeRate) {
	}

	public record Bowler(String name, double overs, int maidens, int runs, int wickets, Double economy, int wides, int noBalls) {
	}

	/** One innings: "Bengal Inning 1", its score line and the batting and bowling cards. */
	public record Innings(String title, String score, List<Batter> batting, List<Bowler> bowling) {
	}

	/** [played] is true when the player batted or bowled; null when the scorecard is not known. */
	public record Player(String name, String role, Boolean played) {
	}

	public record Squad(String team, List<Player> players) {
	}

	/**
	 * Everything known about one match. The scorecard and squads are costly on the provider's free plan,
	 * so they may be missing: [scorecardNote] and [squadNote] then say why. [stale] marks data older than
	 * it should be because today's provider allowance is used up.
	 */
	public record MatchDetail(
			String id,
			String sport,
			String title,
			String name,
			String status,
			String state,
			Instant startsAt,
			String venue,
			String toss,
			String winner,
			List<TeamScore> teams,
			List<Innings> innings,
			String scorecardNote,
			List<Squad> squads,
			String squadNote,
			boolean stale,
			Instant fetchedAt) {
	}
}
