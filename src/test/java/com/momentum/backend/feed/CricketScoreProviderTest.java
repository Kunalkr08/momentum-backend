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

	private static final String DETAIL_LIST = """
			{"status":"success","data":[
			 {"id":"d1","name":"Bengal vs Odisha, Group D, Vijay Hazare Trophy, 2026","matchType":"odi","status":"Bengal won by 48 runs",
			  "venue":"Ranchi","dateTimeGMT":"2026-12-19T03:30:00","matchStarted":true,"matchEnded":true,"fantasyEnabled":true,"hasSquad":true,
			  "teams":["Bengal","Odisha"],"score":[]},
			 {"id":"d2","name":"Goa vs Kerala, Group D, Vijay Hazare Trophy, 2026","matchType":"odi","status":"Goa won",
			  "dateTimeGMT":"2026-12-19T03:30:00","matchStarted":true,"matchEnded":true,"fantasyEnabled":true,
			  "teams":["Goa","Kerala"],"score":[]}
			]}""";
	private static final String SCORECARD = """
			{"status":"success","data":{"id":"d1","name":"Bengal vs Odisha, Group D, Vijay Hazare Trophy, 2026","matchType":"odi",
			 "status":"Bengal won by 48 runs","venue":"Ranchi","dateTimeGMT":"2026-12-19T03:30:00","teams":["Bengal","Odisha"],
			 "tossWinner":"odisha","tossChoice":"bowl","matchWinner":"Bengal","matchStarted":true,"matchEnded":true,"fantasyEnabled":true,
			 "score":[{"r":442,"w":4,"o":50,"inning":"Bengal Inning 1"},{"r":394,"w":10,"o":47.4,"inning":"Odisha Inning 1"}],
			 "scorecard":[{"inning":"Bengal Inning 1",
			   "batting":[{"batsman":{"name":"Abishek Porel"},"dismissal-text":"c Yadav b Ahmad","r":109,"b":73,"4s":17,"6s":2,"sr":149.32}],
			   "bowling":[{"bowler":{"name":"Rajesh Mohanty"},"o":10,"m":1,"r":73,"w":1,"nb":0,"wd":0,"eco":7.3}]}]}}""";
	private static final String SQUAD = """
			{"status":"success","data":[{"teamName":"Bengal","players":[
			  {"name":"Abishek Porel","role":"WK-Batsman"},{"name":"Akash Deep","role":"Bowler"}]}]}""";

	@Test
	void matchDetailHasScorecardAndSquadsAndIsKeptOnceFinished() {
		FakeFetcher fetcher = new FakeFetcher()
				.answer("currentMatches", DETAIL_LIST)
				.answer("match_scorecard", SCORECARD)
				.answer("match_squad", SQUAD);
		var properties = new FeedProperties("", null, 3, "key", "India", null, null, 70, null);
		var provider = new CricketScoreProvider(fetcher, properties, clock);
		provider.scores(List.of("India"));

		FeedDtos.MatchDetail detail = provider.detail("d1", List.of("India")).orElseThrow();

		assertEquals("Odisha won the toss and chose to bowl", detail.toss());
		assertEquals("Ranchi", detail.venue());
		assertEquals("442/4 (50 ov)", detail.innings().get(0).score());
		assertEquals("Bengal innings", detail.innings().get(0).title());
		assertEquals(new FeedDtos.Batter("Abishek Porel", "c Yadav b Ahmad", 109, 73, 17, 2, 149.32), detail.innings().get(0).batting().get(0));
		assertEquals(1, detail.innings().get(0).bowling().get(0).wickets());
		var squad = detail.squads().get(0).players();
		assertEquals(Boolean.TRUE, squad.get(0).played());
		assertEquals(Boolean.FALSE, squad.get(1).played());
		assertEquals("WK-Batsman", squad.get(0).role());

		clock.advance(Duration.ofDays(2));
		provider.detail("d1", List.of("India"));
		assertEquals(1, fetcher.count("match_scorecard"));
		assertEquals(1, fetcher.count("match_squad"));
	}

	@Test
	void matchDetailsNeverEatTheScoresAllowance() {
		FakeFetcher fetcher = new FakeFetcher()
				.answer("currentMatches", DETAIL_LIST)
				.answer("match_scorecard", SCORECARD)
				.answer("match_squad", SQUAD);
		// 70 a day, about 43 kept for the rest of the day's scores: room for d1's scorecard and squad only.
		var properties = new FeedProperties("", null, 3, "key", "India", null, null, 70, null);
		var provider = new CricketScoreProvider(fetcher, properties, clock);
		provider.scores(List.of("India"));
		provider.detail("d1", List.of("India"));

		FeedDtos.MatchDetail second = provider.detail("d2", List.of("India")).orElseThrow();

		assertTrue(second.innings().isEmpty());
		assertTrue(second.scorecardNote().contains("used up"));
		assertEquals(1, fetcher.count("match_scorecard"));
	}

	@Test
	void unknownMatchIsEmpty() {
		var provider = new CricketScoreProvider(
				new FakeFetcher().answer("match_info", "{\"status\":\"failure\",\"reason\":\"not found\"}"),
				FeedTestSupport.properties("", "key"), clock);
		assertTrue(provider.detail("missing-id", List.of("India")).isEmpty());
	}

	@Test
	void noKeyMeansNoRequests() {
		FakeFetcher fetcher = new FakeFetcher();
		var provider = new CricketScoreProvider(fetcher, FeedTestSupport.properties("", ""), clock);

		assertTrue(provider.liveMatches(List.of("India")).isEmpty());
		assertTrue(fetcher.requests.isEmpty());
	}
}
