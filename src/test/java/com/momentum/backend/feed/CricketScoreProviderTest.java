package com.momentum.backend.feed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class CricketScoreProviderTest {
	private static final String LIVE = """
			{"status":"success","data":[
			 {"id":"m1","matchType":"t20","status":"India need 24 runs in 15 balls","matchStarted":true,"matchEnded":false,
			  "teams":["India","Australia"],
			  "teamInfo":[{"name":"India","shortname":"IND"},{"name":"Australia","shortname":"AUS"}],
			  "score":[{"r":185,"w":7,"o":20,"inning":"Australia Inning 1"},{"r":162,"w":4,"o":17.3,"inning":"India Inning 1"}]},
			 {"id":"m2","matchStarted":true,"matchEnded":false,"teams":["England","South Africa"],"score":[]},
			 {"id":"m3","matchStarted":true,"matchEnded":true,"teams":["India","New Zealand"],"score":[]}
			]}""";
	private static final String NONE = "{\"status\":\"success\",\"data\":[]}";
	private final MutableClock clock = new MutableClock(Instant.parse("2026-12-20T10:00:00Z"));

	@Test
	void showsOnlyLiveMatchesOfFollowedTeams() {
		var provider = new CricketScoreProvider(new FakeFetcher().answer("cricapi", LIVE), FeedTestSupport.properties("", "key"), clock);

		List<FeedDtos.LiveMatch> matches = provider.liveMatches(List.of("India"));

		assertEquals(1, matches.size());
		var match = matches.get(0);
		assertEquals("T20", match.title());
		assertEquals(new FeedDtos.TeamScore("India", "IND", "162/4", "17.3 overs"), match.teams().get(0));
		assertEquals(new FeedDtos.TeamScore("Australia", "AUS", "185/7", "20 overs"), match.teams().get(1));
	}

	@Test
	void pollsOftenOnlyWhileAMatchIsLive() {
		FakeFetcher idle = new FakeFetcher().answer("cricapi", NONE);
		var provider = new CricketScoreProvider(idle, FeedTestSupport.properties("", "key"), clock);
		provider.liveMatches(List.of("India"));
		clock.advance(Duration.ofMinutes(10));
		assertTrue(provider.liveMatches(List.of("India")).isEmpty());
		assertEquals(1, idle.requests.size());

		FakeFetcher live = new FakeFetcher().answer("cricapi", LIVE);
		var liveProvider = new CricketScoreProvider(live, FeedTestSupport.properties("", "key"), clock);
		liveProvider.liveMatches(List.of("India"));
		clock.advance(Duration.ofMinutes(6));
		liveProvider.liveMatches(List.of("India"));
		assertEquals(2, live.requests.size());
	}

	private static final String CURRENT = """
			{"status":"success","data":[
			 {"id":"r1","name":"Bahrain vs Bhutan, Final, Bhutan T20I Tri-Series, 2026","matchType":"t20",
			  "status":"Bahrain won by 44 runs","dateTimeGMT":"2026-12-19T07:30:00","matchStarted":true,"matchEnded":true,
			  "teams":["Bahrain","Bhutan"],
			  "score":[{"r":173,"w":5,"o":20,"inning":"bahrain Inning 1"},{"r":129,"w":9,"o":20,"inning":"Bahrain,Bhutan Inning 1"}]},
			 {"id":"r2","name":"India vs Australia, 1st ODI, Australia tour of India, 2026","matchType":"odi",
			  "status":"India won by 6 wkts","dateTimeGMT":"2026-12-15T08:00:00","matchStarted":true,"matchEnded":true,
			  "teams":["India","Australia"],"score":[]},
			 {"id":"l1","name":"Mumbai vs Goa, Group B, Vijay Hazare Trophy, 2026","matchType":"odi",
			  "status":"Goa opt to bowl","dateTimeGMT":"2026-12-20T03:30:00","matchStarted":true,"matchEnded":false,
			  "teams":["Mumbai","Goa"],"score":[]}
			]}""";
	private static final String FIXTURES = """
			{"status":"success","data":[
			 {"id":"u1","name":"Thailand vs Philippines, Final, Thailand T20I Tri-Series, 2026","matchType":"t20",
			  "status":"Match starts at Dec 21, 06:30 GMT","dateTimeGMT":"2026-12-21T06:30:00","matchStarted":false,"matchEnded":false,
			  "teams":["Thailand","Philippines"]},
			 {"id":"u2","name":"Tbc vs Tbc, Final, Vijay Hazare Trophy, 2026","dateTimeGMT":"2027-01-08T03:30:00",
			  "matchStarted":false,"matchEnded":false,"teams":["Tbc","Tbc"]},
			 {"id":"u3","name":"Old vs Gone, 1st Match, Past Cup, 2026","dateTimeGMT":"2026-12-01T03:30:00",
			  "matchStarted":false,"matchEnded":false,"teams":["Old","Gone"]}
			]}""";

	@Test
	void scoreBoardHasLiveRecentAndUpcomingWithFollowedTeamsFirst() {
		FakeFetcher fetcher = new FakeFetcher().answer("currentMatches", CURRENT).answer("/matches", FIXTURES);
		var provider = new CricketScoreProvider(fetcher, FeedTestSupport.properties("", "key"), clock);

		FeedDtos.ScoreBoard board = provider.scores(List.of("India"));

		assertEquals(List.of("l1"), board.live().stream().map(FeedDtos.ScoreMatch::id).toList());
		assertEquals(List.of("r2", "r1"), board.recent().stream().map(FeedDtos.ScoreMatch::id).toList());
		assertTrue(board.recent().get(0).followed());
		assertEquals(List.of("u1"), board.upcoming().stream().map(FeedDtos.ScoreMatch::id).toList());
		assertEquals(Instant.parse("2026-12-21T06:30:00Z"), board.upcoming().get(0).startsAt());
		assertEquals("T20 · Bhutan T20I Tri-Series", board.recent().get(1).title());
		// "Bahrain,Bhutan Inning 1" is Bhutan's: Bahrain already batted.
		assertEquals("173/5", board.recent().get(1).teams().get(0).score());
		assertEquals("129/9", board.recent().get(1).teams().get(1).score());

		clock.advance(Duration.ofMinutes(20));
		provider.scores(List.of("India"));
		assertEquals(1, fetcher.count("currentMatches"));
		assertEquals(1, fetcher.count("/matches"));
	}

	@Test
	void noKeyMeansNoRequests() {
		FakeFetcher fetcher = new FakeFetcher();
		var provider = new CricketScoreProvider(fetcher, FeedTestSupport.properties("", ""), clock);

		assertTrue(provider.liveMatches(List.of("India")).isEmpty());
		assertTrue(fetcher.requests.isEmpty());
	}
}
