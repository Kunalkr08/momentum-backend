package com.momentum.backend.feed;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Live cricket from CricketData (CricAPI). The provider is asked often only while a followed team is
 * playing ({@link FeedProperties#liveScoreTtl()}); otherwise it is checked rarely, just to notice a match
 * starting ({@link FeedProperties#idleScoreTtl()}). Requests stop for the day at the daily limit.
 */
@Component
class CricketScoreProvider implements LiveScoreProvider {
	private static final Logger log = LoggerFactory.getLogger(CricketScoreProvider.class);
	private static final String CURRENT_MATCHES = "https://api.cricapi.com/v1/currentMatches?offset=0&apikey=";
	private static final String CACHE_KEY = "cricket";

	private final JsonFetcher fetcher;
	private final FeedProperties properties;
	private final DailyBudget budget;
	private final TtlCache<String, List<FeedDtos.LiveMatch>> cache;

	@Autowired
	CricketScoreProvider(JsonFetcher fetcher, FeedProperties properties) {
		this(fetcher, properties, Clock.systemUTC());
	}

	CricketScoreProvider(JsonFetcher fetcher, FeedProperties properties, Clock clock) {
		this.fetcher = fetcher;
		this.properties = properties;
		this.budget = new DailyBudget(clock, properties.cricapiDailyLimit());
		this.cache = new TtlCache<>(clock, 1);
	}

	@Override
	public synchronized List<FeedDtos.LiveMatch> liveMatches(List<String> followedTeams) {
		if (properties.cricapiKey().isEmpty() || followedTeams.isEmpty()) return List.of();
		var fresh = cache.fresh(CACHE_KEY);
		if (fresh.isPresent()) return fresh.get();
		List<FeedDtos.LiveMatch> last = cache.any(CACHE_KEY).orElse(List.of());
		if (!budget.tryAcquire()) {
			log.warn("CricAPI daily limit of {} reached; no more live score requests today", properties.cricapiDailyLimit());
			cache.put(CACHE_KEY, List.of(), properties.idleScoreTtl());
			return List.of();
		}
		try {
			JsonNode body = fetcher.get(URI.create(CURRENT_MATCHES
					+ URLEncoder.encode(properties.cricapiKey(), StandardCharsets.UTF_8)));
			if (!"success".equalsIgnoreCase(body.path("status").asString(""))) {
				throw new FeedUnavailableException("CricAPI answered " + body.path("status").asString("without a status"));
			}
			List<FeedDtos.LiveMatch> live = parse(body.path("data"), followedTeams);
			cache.put(CACHE_KEY, live, live.isEmpty() ? properties.idleScoreTtl() : properties.liveScoreTtl());
			return live;
		} catch (FeedUnavailableException exception) {
			log.warn("Live cricket unavailable: {}", exception.getMessage());
			cache.put(CACHE_KEY, last, properties.liveScoreTtl());
			return last;
		}
	}

	static List<FeedDtos.LiveMatch> parse(JsonNode matches, List<String> followedTeams) {
		List<FeedDtos.LiveMatch> live = new ArrayList<>();
		for (JsonNode match : matches) {
			if (!match.path("matchStarted").asBoolean(false) || match.path("matchEnded").asBoolean(false)) continue;
			List<String> teamNames = new ArrayList<>();
			for (JsonNode team : match.path("teams")) teamNames.add(team.asString(""));
			if (teamNames.stream().noneMatch(name -> follows(name, followedTeams))) continue;

			List<FeedDtos.TeamScore> teams = new ArrayList<>();
			for (String name : teamNames) {
				String shortName = shortNameFor(match.path("teamInfo"), name);
				JsonNode latest = null;
				for (JsonNode inning : match.path("score")) {
					String label = inning.path("inning").asString("").toLowerCase(Locale.ROOT);
					if (label.startsWith(name.toLowerCase(Locale.ROOT))) latest = inning;
				}
				String score = null;
				String detail = null;
				if (latest != null) {
					score = latest.path("r").asInt(0) + "/" + latest.path("w").asInt(0);
					detail = formatOvers(latest.path("o")) + " overs";
				}
				teams.add(new FeedDtos.TeamScore(name, shortName, score, detail));
			}
			String series = match.path("matchType").asString("").toUpperCase(Locale.ROOT);
			live.add(new FeedDtos.LiveMatch(
					match.path("id").asString(""),
					"cricket",
					series.isEmpty() ? "Cricket" : "Cricket · " + series,
					match.path("status").asString(""),
					teams));
		}
		return live;
	}

	private static boolean follows(String teamName, List<String> followedTeams) {
		String name = teamName.toLowerCase(Locale.ROOT);
		return followedTeams.stream().anyMatch(followed -> {
			String wanted = followed.toLowerCase(Locale.ROOT);
			// "India" follows "India" but not "India A" or "India Women"; spell those out to follow them.
			return name.equals(wanted);
		});
	}

	private static String shortNameFor(JsonNode teamInfo, String name) {
		for (JsonNode info : teamInfo) {
			if (name.equalsIgnoreCase(info.path("name").asString(""))) {
				String shortName = info.path("shortname").asString("");
				if (!shortName.isBlank()) return shortName.toUpperCase(Locale.ROOT);
			}
		}
		String letters = name.replaceAll("[^A-Za-z]", "");
		return letters.substring(0, Math.min(3, letters.length())).toUpperCase(Locale.ROOT);
	}

	private static String formatOvers(JsonNode overs) {
		double value = overs.asDouble(0);
		return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
	}
}
