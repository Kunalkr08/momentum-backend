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
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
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
	/** What a scorecard or squad request costs on CricAPI's free plan, in daily hits. */
	static final int COSTLY_REQUEST = 10;
	static final Duration LIVE_DETAIL_TTL = Duration.ofMinutes(20);
	static final Duration SQUAD_TTL = Duration.ofHours(6);
	private static final Duration FOREVER = Duration.ofDays(3650);
	private final Set<String> limitReached = new HashSet<>();

	private final JsonFetcher fetcher;
	private final FeedProperties properties;
	private final Clock clock;
	private final DailyBudget budget;
	private final TtlCache<String, List<Match>> cache;
	/** Match details by "info:", "card:" or "squad:" plus the match id; an empty value means "not available". */
	private final TtlCache<String, Optional<JsonNode>> details;

	/** One parsed match. [state] is "live", "result" or "upcoming". */
	record Match(
			String id,
			String title,
			String name,
			String status,
			String state,
			Instant startsAt,
			String venue,
			boolean hasScorecard,
			boolean hasSquad,
			List<FeedDtos.TeamScore> teams) {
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
		this.details = new TtlCache<>(clock, 300);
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

	/**
	 * One match in detail, or empty if the provider does not know it. The scorecard and squads cost
	 * {@link #COSTLY_REQUEST} of the daily allowance each on CricAPI's free plan, so they are fetched only
	 * while what the score lists still need today would be left ({@link #keepForScores()}), and kept: for good once a
	 * match is over, {@link #LIVE_DETAIL_TTL} while it is live and {@link #SQUAD_TTL} before it starts.
	 */
	public synchronized Optional<FeedDtos.MatchDetail> detail(String id, List<String> followedTeams) {
		if (properties.cricapiKey().isEmpty() || !id.matches("[A-Za-z0-9-]{1,64}")) return Optional.empty();
		boolean[] stale = {false};
		Match match = known(id).orElse(null);
		JsonNode info = null;
		if (match == null) {
			info = detailPart("info:" + id, "match_info", id, 1, Duration.ofMinutes(10), stale).orElse(null);
			if (info == null) return Optional.empty();
			match = parseOne(info);
			if (match == null) return Optional.empty();
		}

		String cardNote = null;
		JsonNode card = null;
		if ("upcoming".equals(match.state())) {
			cardNote = "The scorecard starts when the match does.";
		} else if (!match.hasScorecard()) {
			cardNote = "The scorecard isn't available for this match.";
		} else {
			Duration ttl = "result".equals(match.state()) ? FOREVER : LIVE_DETAIL_TTL;
			card = detailPart("card:" + id, "match_scorecard", id, COSTLY_REQUEST, ttl, stale).orElse(null);
			if (card == null) cardNote = noteFor("card:" + id, "scorecard");
		}

		String squadNote = null;
		JsonNode squad = null;
		if (!match.hasSquad()) {
			squadNote = "Squads aren't available for this match.";
		} else {
			Duration ttl = switch (match.state()) {
				case "result" -> FOREVER;
				case "live" -> LIVE_DETAIL_TTL;
				default -> SQUAD_TTL;
			};
			squad = detailPart("squad:" + id, "match_squad", id, COSTLY_REQUEST, ttl, stale).orElse(null);
			if (squad == null) squadNote = noteFor("squad:" + id, "squads");
		}

		JsonNode source = card != null ? card : info;
		List<FeedDtos.Innings> innings = card == null ? List.of() : parseInnings(card.path("scorecard"), card.path("score"));
		Set<String> played = new HashSet<>();
		for (FeedDtos.Innings inning : innings) {
			inning.batting().forEach(batter -> played.add(batter.name().toLowerCase(Locale.ROOT)));
			inning.bowling().forEach(bowler -> played.add(bowler.name().toLowerCase(Locale.ROOT)));
		}
		List<FeedDtos.Squad> squads = squad == null ? List.of() : parseSquads(squad, card == null ? null : played);
		if (squad != null && squads.isEmpty()) squadNote = "Squads haven't been announced yet.";

		Match header = card != null ? Optional.ofNullable(parseOne(card)).orElse(match) : match;
		return Optional.of(new FeedDtos.MatchDetail(
				header.id(),
				"cricket",
				header.title(),
				header.name(),
				header.status(),
				header.state(),
				header.startsAt(),
				header.venue().isEmpty() ? null : header.venue(),
				source == null ? null : tossText(source, header.teams()),
				source == null ? null : blankToNull(source.path("matchWinner").asString("")),
				header.teams(),
				innings,
				innings.isEmpty() && cardNote == null ? "The scorecard isn't available for this match." : cardNote,
				squads,
				squadNote,
				stale[0],
				Instant.now(clock)));
	}

	private Optional<Match> known(String id) {
		for (String key : List.of(CURRENT, FIXTURES)) {
			for (Match match : cache.any(key).orElse(List.of())) {
				if (match.id().equals(id)) return Optional.of(match);
			}
		}
		return Optional.empty();
	}

	/** A cached detail, or a fresh one if the allowance permits, or the last one we had (marked stale). */
	private Optional<JsonNode> detailPart(String key, String endpoint, String id, int cost, Duration ttl, boolean[] stale) {
		var fresh = details.fresh(key);
		if (fresh.isPresent()) return fresh.get();
		Optional<JsonNode> last = details.any(key).orElse(Optional.empty());
		if (!budget.tryAcquire(cost, keepForScores())) {
			log.info("Skipping CricAPI {} for {}: keeping today's allowance for scores", endpoint, id);
			if (last.isPresent()) stale[0] = true;
			else limitReached.add(key);
			return last;
		}
		limitReached.remove(key);
		try {
			JsonNode body = fetcher.get(URI.create(API + endpoint + "?apikey="
					+ URLEncoder.encode(properties.cricapiKey(), StandardCharsets.UTF_8)
					+ "&id=" + URLEncoder.encode(id, StandardCharsets.UTF_8)));
			// CricAPI reports today's hits on the key: count those used before this server started too.
			budget.atLeast(body.path("info").path("hitsToday").asInt(0));
			if (!"success".equalsIgnoreCase(body.path("status").asString(""))) {
				// "not found" and the like: remember there is nothing, for a while, so we don't pay again.
				details.put(key, Optional.empty(), Duration.ofHours(6));
				return Optional.empty();
			}
			Optional<JsonNode> data = Optional.of(body.path("data"));
			details.put(key, data, ttl);
			return data;
		} catch (FeedUnavailableException exception) {
			log.warn("CricAPI {} unavailable: {}", endpoint, exception.getMessage());
			if (last.isPresent()) stale[0] = true;
			return last;
		}
	}

	/**
	 * Hits the score lists still need today (the allowance resets at midnight UTC): one "currentMatches"
	 * per idle period and one "matches" per {@link #FIXTURES_TTL}, plus a few spare for a live match.
	 */
	int keepForScores() {
		Instant now = clock.instant();
		Instant midnight = now.atZone(ZoneOffset.UTC).toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
		double hoursLeft = Duration.between(now, midnight).toMinutes() / 60.0;
		double perHour = 60.0 / Math.max(1, properties.idleScoreTtl().toMinutes()) + 1.0 / FIXTURES_TTL.toHours();
		return (int) Math.ceil(hoursLeft * perHour) + 10;
	}

	private String noteFor(String key, String what) {
		return limitReached.contains(key)
				? "Today's free allowance for match details is used up. The " + what + " will load tomorrow."
				: "The " + what + " isn't available for this match.";
	}

	static List<FeedDtos.Innings> parseInnings(JsonNode scorecard, JsonNode scores) {
		List<FeedDtos.Innings> innings = new ArrayList<>();
		List<String> battedSoFar = new ArrayList<>();
		for (JsonNode inning : scorecard) {
			String title = inning.path("inning").asString("");
			String label = displayTitle(title, battedSoFar);
			String scoreLine = null;
			for (JsonNode score : scores) {
				if (score.path("inning").asString("").equalsIgnoreCase(title)) {
					scoreLine = score.path("r").asInt(0) + "/" + score.path("w").asInt(0)
							+ " (" + formatOvers(score.path("o")) + " ov)";
				}
			}
			List<FeedDtos.Batter> batting = new ArrayList<>();
			for (JsonNode batter : inning.path("batting")) {
				String name = batter.path("batsman").path("name").asString("").trim();
				if (name.isEmpty()) continue;
				batting.add(new FeedDtos.Batter(
						name,
						blankToNull(batter.path("dismissal-text").asString("").trim()),
						batter.path("r").asInt(0),
						batter.path("b").asInt(0),
						batter.path("4s").asInt(0),
						batter.path("6s").asInt(0),
						batter.has("sr") ? batter.path("sr").asDouble(0) : null));
			}
			List<FeedDtos.Bowler> bowling = new ArrayList<>();
			for (JsonNode bowler : inning.path("bowling")) {
				String name = bowler.path("bowler").path("name").asString("").trim();
				if (name.isEmpty()) continue;
				bowling.add(new FeedDtos.Bowler(
						name,
						bowler.path("o").asDouble(0),
						bowler.path("m").asInt(0),
						bowler.path("r").asInt(0),
						bowler.path("w").asInt(0),
						bowler.has("eco") ? bowler.path("eco").asDouble(0) : null,
						bowler.path("wd").asInt(0),
						bowler.path("nb").asInt(0)));
			}
			innings.add(new FeedDtos.Innings(label, scoreLine, batting, bowling));
		}
		return innings;
	}

	/** Squads per team; [played] (names in lower case) marks who batted or bowled, when known. */
	static List<FeedDtos.Squad> parseSquads(JsonNode squads, Set<String> played) {
		List<FeedDtos.Squad> parsed = new ArrayList<>();
		for (JsonNode team : squads) {
			String name = team.path("teamName").asString("").trim();
			List<FeedDtos.Player> players = new ArrayList<>();
			for (JsonNode player : team.path("players")) {
				String playerName = player.path("name").asString("").trim();
				if (playerName.isEmpty()) continue;
				players.add(new FeedDtos.Player(
						playerName,
						blankToNull(player.path("role").asString("").trim()),
						played == null ? null : played.contains(playerName.toLowerCase(Locale.ROOT))));
			}
			if (!name.isEmpty() && !players.isEmpty()) parsed.add(new FeedDtos.Squad(name, players));
		}
		return parsed;
	}

	/** "Odisha won the toss and chose to bowl", with the team named as in the match. */
	private static String tossText(JsonNode match, List<FeedDtos.TeamScore> teams) {
		String winner = match.path("tossWinner").asString("").trim();
		if (winner.isEmpty()) return null;
		for (FeedDtos.TeamScore team : teams) {
			if (team.name().equalsIgnoreCase(winner)) winner = team.name();
		}
		String choice = match.path("tossChoice").asString("").trim().toLowerCase(Locale.ROOT);
		return choice.isEmpty() ? winner + " won the toss" : winner + " won the toss and chose to " + choice;
	}

	/**
	 * "Thailand innings" from "Thailand Inning 1", and from CricAPI's "Thailand,Singapore Inning 1" the
	 * team that has not batted yet ({@link #latestInnings} explains these labels).
	 */
	private static String displayTitle(String raw, List<String> battedSoFar) {
		int cut = raw.toLowerCase(Locale.ROOT).lastIndexOf(" inning");
		String who = (cut >= 0 ? raw.substring(0, cut) : raw).trim();
		String number = cut >= 0 ? raw.substring(cut + " inning".length()).trim() : "";
		String team = who;
		if (who.contains(",")) {
			team = java.util.Arrays.stream(who.split(","))
					.map(String::trim)
					.filter(name -> battedSoFar.stream().noneMatch(name::equalsIgnoreCase))
					.findFirst()
					.orElse(who.split(",")[0].trim());
		}
		if (!team.isEmpty()) team = Character.toUpperCase(team.charAt(0)) + team.substring(1);
		battedSoFar.add(team);
		boolean second = number.equals("2");
		return team + (second ? " 2nd innings" : " innings");
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value;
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
			// CricAPI reports today's hits on the key: count those used before this server started too.
			budget.atLeast(body.path("info").path("hitsToday").asInt(0));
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
			Match one = parseOne(match);
			if (one != null) parsed.add(one);
		}
		return parsed;
	}

	static Match parseOne(JsonNode match) {
		List<String> teamNames = new ArrayList<>();
		for (JsonNode team : match.path("teams")) teamNames.add(team.asString(""));
		if (teamNames.size() != 2 || teamNames.stream().anyMatch(name -> name.isBlank() || name.equalsIgnoreCase("tbc"))) return null;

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
		return new Match(
				match.path("id").asString(""),
				titleFor(match),
				match.path("name").asString(""),
				match.path("status").asString(""),
				state,
				parseStart(match.path("dateTimeGMT").asString("")),
				match.path("venue").asString("").trim(),
				match.path("fantasyEnabled").asBoolean(false) || match.path("bbbEnabled").asBoolean(false),
				match.path("hasSquad").asBoolean(false),
				teams);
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
