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
		assertEquals("Cricket · T20", match.title());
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

	@Test
	void noKeyMeansNoRequests() {
		FakeFetcher fetcher = new FakeFetcher();
		var provider = new CricketScoreProvider(fetcher, FeedTestSupport.properties("", ""), clock);

		assertTrue(provider.liveMatches(List.of("India")).isEmpty());
		assertTrue(fetcher.requests.isEmpty());
	}
}
