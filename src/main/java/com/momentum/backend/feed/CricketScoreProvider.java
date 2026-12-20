package com.momentum.backend.feed;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Cricket from CricketData (CricAPI), from two lists. "currentMatches" (live and just finished) is
 * asked often only while a followed team is playing ({@link FeedProperties#liveScoreTtl()}), otherwise
 * rarely ({@link FeedProperties#idleScoreTtl()}). "matches" (for fixtures) is asked every
 * {@link #FIXTURES_TTL}. Requests stop for the day at the daily limit; until then, and after a failure,
 * the last answer is served.
 */
@Component
class CricketScoreProvider implements LiveScoreProvider {
	private static final Logger log = LoggerFactory.getLogger(CricketScoreProvider.class);
	private static final String API = "https://api.cricapi.com/v1/";
	private static final String CURRENT = "current";
	private static final String FIXTURES = "fixtures";
	static final Duration FIXTURES_TTL = Duration.ofHours(3);
	private static final int MAX_LIVE = 3;
	private static final int MAX_RECENT = 5;
	private static final int MAX_UPCOMING = 5;

	private final JsonFetcher fetcher;
	private final FeedProperties properties;
	private final Clock clock;
	private final DailyBudget budget;
	private final TtlCache<String, List<Match>> cache;

	/** One parsed match. [state] is "live", "result" or "upcoming". */
	record Match(String id, String title, String status, String state, Instant startsAt, List<FeedDtos.TeamScore> teams) {
		boolean involves(List<String> followedTeams) {
			return teams.stream().anyMatch(team -> follows(team.name(), followedTeams));
		}

		FeedDtos.ScoreMatch toScore(List<String> followedTeams) {
			return new FeedDtos.ScoreMatch(id, "cricket", title, status, state, startsAt, involves(followedTeams), teams);
		}
	}

	@Autowired
	CricketScoreProvider(JsonFetcher fetcher, FeedProperties properties) {
		this(fetcher, properties, Clock.systemUTC());
	}

	CricketScoreProvider(JsonFetcher fetcher, FeedProperties properties, Clock clock) {
		this.fetcher = fetcher;
		this.properties = properties;
		this.clock = clock;
		this.budget = new DailyBudget(clock, properties.cricapiDailyLimit());
		this.cache = new TtlCache<>(clock, 2);
	}

	@Override
	public synchronized List<FeedDtos.LiveMatch> liveMatches(List<String> followedTeams) {
		if (followedTeams.isEmpty()) return List.of();
		return current(followedTeams).stream()
				.filter(match -> "live".equals(match.state()) && match.involves(followedTeams))
				.map(match -> new FeedDtos.LiveMatch(match.id(), "cricket", match.title(), match.status(), match.teams()))
				.toList();
	}

	@Override
	public synchronized FeedDtos.ScoreBoard scores(List<String> followedTeams) {
		List<Match> current = current(followedTeams);
		Comparator<Match> followedFirst = Comparator.comparing((Match match) -> !match.involves(followedTeams));
		Comparator<Match> newestFirst = Comparator.comparing(Match::startsAt, Comparator.nullsLast(Comparator.reverseOrder()));
		Comparator<Match> soonestFirst = Comparator.comparing(Match::startsAt, Comparator.nullsLast(Comparator.naturalOrder()));

		List<FeedDtos.ScoreMatch> live = current.stream()
				.filter(match -> "live".equals(match.state()))
				.sorted(followedFirst.thenComparing(newestFirst))
				.limit(MAX_LIVE)
				.map(match -> match.toScore(followedTeams))
				.toList();
		List<FeedDtos.ScoreMatch> recent = current.stream()
				.filter(match -> "result".equals(match.state()))
				.sorted(followedFirst.thenComparing(newestFirst))
				.limit(MAX_RECENT)
				.map(match -> match.toScore(followedTeams))
				.toList();
		Instant now = Instant.now(clock);
		List<FeedDtos.ScoreMatch> upcoming = fixtures().stream()
				.filter(match -> "upcoming".equals(match.state()) && match.startsAt() != null && match.startsAt().isAfter(now))
				.sorted(followedFirst.thenComparing(soonestFirst))
				.limit(MAX_UPCOMING)
				.map(match -> match.toScore(followedTeams))
				.toList();
		return new FeedDtos.ScoreBoard(live, recent, upcoming);
	}

	private List<Match> current(List<String> followedTeams) {
		return load(CURRENT, "currentMatches", matches -> matches.stream()
				.anyMatch(match -> "live".equals(match.state()) && match.involves(followedTeams))
				? properties.liveScoreTtl() : properties.idleScoreTtl());
	}

	private List<Match> fixtures() {
		return load(FIXTURES, "matches", matches -> FIXTURES_TTL);
	}

	private List<Match> load(String cacheKey, String endpoint, Function<List<Match>, Duration> ttlFor) {
		if (properties.cricapiKey().isEmpty()) return List.of();
		var fresh = cache.fresh(cacheKey);
		if (fresh.isPresent()) return fresh.get();
		List<Match> last = cache.any(cacheKey).orElse(List.of());
		if (!budget.tryAcquire()) {
			log.warn("CricAPI daily limit of {} reached; no more score requests today", properties.cricapiDailyLimit());
			cache.put(cacheKey, last, properties.idleScoreTtl());
			return last;
		}
		try {
			JsonNode body = fetcher.get(URI.create(API + endpoint + "?offset=0&apikey="
					+ URLEncoder.encode(properties.cricapiKey(), StandardCharsets.UTF_8)));
			if (!"success".equalsIgnoreCase(body.path("status").asString(""))) {
				throw new FeedUnavailableException("CricAPI answered " + body.path("status").asString("without a status"));
			}
			List<Match> matches = parse(body.path("data"));
			cache.put(cacheKey, matches, ttlFor.apply(matches));
			return matches;
		} catch (FeedUnavailableException exception) {
			log.warn("Cricket scores unavailable: {}", exception.getMessage());
			cache.put(cacheKey, last, properties.liveScoreTtl());
			return last;
		}
	}

	static List<Match> parse(JsonNode matches) {
		List<Match> parsed = new ArrayList<>();
		for (JsonNode match : matches) {
			List<String> teamNames = new ArrayList<>();
			for (JsonNode team : match.path("teams")) teamNames.add(team.asString(""));
			if (teamNames.size() != 2 || teamNames.stream().anyMatch(name -> name.isBlank() || name.equalsIgnoreCase("tbc"))) continue;

			boolean started = match.path("matchStarted").asBoolean(false);
			boolean ended = match.path("matchEnded").asBoolean(false);
			String state = ended ? "result" : started ? "live" : "upcoming";

			JsonNode[] latest = latestInnings(match.path("score"), teamNames);
			List<FeedDtos.TeamScore> teams = new ArrayList<>();
			for (int index = 0; index < 2; index++) {
				String name = teamNames.get(index);
				JsonNode inning = latest[index];
				String score = inning == null ? null : inning.path("r").asInt(0) + "/" + inning.path("w").asInt(0);
				String detail = inning == null ? null : formatOvers(inning.path("o")) + " overs";
				teams.add(new FeedDtos.TeamScore(name, shortNameFor(match.path("teamInfo"), name), score, detail));
			}
			parsed.add(new Match(
					match.path("id").asString(""),
					titleFor(match),
					match.path("status").asString(""),
					state,
					parseStart(match.path("dateTimeGMT").asString("")),
					teams));
		}
		return parsed;
	}

	/**
	 * Each team's latest innings. CricAPI labels most innings "Team Inning 1", but sometimes names both
	 * teams ("India,Australia Inning 1"), and not always in batting order: such an innings goes to the
	 * team with fewer innings so far.
	 */
	private static JsonNode[] latestInnings(JsonNode innings, List<String> teamNames) {
		JsonNode[] latest = new JsonNode[2];
		int[] count = new int[2];
		List<JsonNode> unclear = new ArrayList<>();
		for (JsonNode inning : innings) {
			String label = inning.path("inning").asString("").toLowerCase(Locale.ROOT);
			int cut = label.lastIndexOf(" inning");
			String who = (cut >= 0 ? label.substring(0, cut) : label).trim();
			int team = who.equals(teamNames.get(0).toLowerCase(Locale.ROOT)) ? 0
					: who.equals(teamNames.get(1).toLowerCase(Locale.ROOT)) ? 1 : -1;
			if (team < 0) {
				unclear.add(inning);
				continue;
			}
			latest[team] = inning;
			count[team]++;
		}
		for (JsonNode inning : unclear) {
			int team = count[0] <= count[1] ? 0 : 1;
			latest[team] = inning;
			count[team]++;
		}
		return latest;
	}

	/** "T20 · Thailand T20I Tri-Series" from "A vs B, 6th Match, Thailand T20I Tri-Series, 2026". */
	private static String titleFor(JsonNode match) {
		String type = match.path("matchType").asString("").toUpperCase(Locale.ROOT);
		String[] parts = match.path("name").asString("").split(", ");
		String series = parts.length >= 3 ? parts[2].trim() : "";
		List<String> pieces = new ArrayList<>();
		pieces.add(type.isEmpty() ? "Cricket" : type);
		if (!series.isEmpty()) pieces.add(series);
		return String.join(" · ", pieces);
	}

	private static Instant parseStart(String value) {
		if (value.isBlank()) return null;
		try {
			return LocalDateTime.parse(value).toInstant(ZoneOffset.UTC);
		} catch (DateTimeParseException exception) {
			return null;
		}
	}

	static boolean follows(String teamName, List<String> followedTeams) {
		String name = teamName.toLowerCase(Locale.ROOT);
		// "India" follows "India" but not "India A" or "India Women"; spell those out to follow them.
		return followedTeams.stream().anyMatch(followed -> name.equals(followed.toLowerCase(Locale.ROOT)));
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
