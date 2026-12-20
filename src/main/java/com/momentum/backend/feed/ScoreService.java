package com.momentum.backend.feed;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ScoreService {
	private final List<LiveScoreProvider> providers;
	private final FeedProperties properties;
	private final Clock clock;

	@Autowired
	public ScoreService(List<LiveScoreProvider> providers, FeedProperties properties) {
		this(providers, properties, Clock.systemUTC());
	}

	ScoreService(List<LiveScoreProvider> providers, FeedProperties properties, Clock clock) {
		this.providers = providers;
		this.properties = properties;
		this.clock = clock;
	}

	public FeedDtos.LiveScoresResponse live() {
		List<String> teams = properties.followedTeamList();
		List<FeedDtos.LiveMatch> matches = new ArrayList<>();
		for (LiveScoreProvider provider : providers) matches.addAll(provider.liveMatches(teams));
		return new FeedDtos.LiveScoresResponse(matches, Instant.now(clock));
	}
}
