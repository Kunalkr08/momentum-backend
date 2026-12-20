package com.momentum.backend.feed;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for the Home screen feed (weather brief, news and live scores).
 * Every third-party call is made here on the server, so no provider key ever ships in the app.
 */
@ConfigurationProperties(prefix = "app.feed")
public record FeedProperties(
		/** GNews API key (https://gnews.io). Blank: news comes from Hacker News (tech) only. */
		String gnewsApiKey,
		/** How long one topic's headlines are reused before GNews is asked again. */
		Duration newsTtl,
		/** Hard cap on GNews requests per UTC day; the free plan allows 100. */
		Integer gnewsDailyLimit,
		/** CricketData / CricAPI key (https://cricketdata.org). Blank: no live cricket. */
		String cricapiKey,
		/** Teams whose live matches are shown, comma separated, matched against team names. */
		String followedTeams,
		/** How long a live score is reused while a followed match is in play. */
		Duration liveScoreTtl,
		/** How often to look for a followed match starting while none is live. */
		Duration idleScoreTtl,
		/** Hard cap on CricAPI requests per UTC day; the free plan allows 100. */
		Integer cricapiDailyLimit,
		/** How long a weather brief is reused for one (rounded) location. */
		Duration briefTtl) {

	public FeedProperties {
		gnewsApiKey = gnewsApiKey == null ? "" : gnewsApiKey.trim();
		cricapiKey = cricapiKey == null ? "" : cricapiKey.trim();
		followedTeams = followedTeams == null ? "" : followedTeams;
		newsTtl = newsTtl == null ? Duration.ofMinutes(90) : newsTtl;
		gnewsDailyLimit = gnewsDailyLimit == null ? 80 : gnewsDailyLimit;
		liveScoreTtl = liveScoreTtl == null ? Duration.ofMinutes(5) : liveScoreTtl;
		idleScoreTtl = idleScoreTtl == null ? Duration.ofMinutes(30) : idleScoreTtl;
		cricapiDailyLimit = cricapiDailyLimit == null ? 90 : cricapiDailyLimit;
		briefTtl = briefTtl == null ? Duration.ofMinutes(30) : briefTtl;
	}

	public List<String> followedTeamList() {
		return Arrays.stream(followedTeams.split(","))
				.map(String::trim)
				.filter(team -> !team.isEmpty())
				.toList();
	}
}
