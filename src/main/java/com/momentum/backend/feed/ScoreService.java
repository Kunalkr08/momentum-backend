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

	/** One cricket match in detail; empty when the provider does not know the id. */
	public java.util.Optional<FeedDtos.MatchDetail> match(String id) {
		for (LiveScoreProvider provider : providers) {
			if (provider instanceof CricketScoreProvider cricket) return cricket.detail(id, properties.followedTeamList());
		}
		return java.util.Optional.empty();
	}

	public FeedDtos.ScoresResponse scores() {
		List<String> teams = properties.followedTeamList();
		List<FeedDtos.ScoreMatch> live = new ArrayList<>();
		List<FeedDtos.ScoreMatch> recent = new ArrayList<>();
		List<FeedDtos.ScoreMatch> upcoming = new ArrayList<>();
		for (LiveScoreProvider provider : providers) {
			FeedDtos.ScoreBoard board = provider.scores(teams);
			live.addAll(board.live());
			recent.addAll(board.recent());
			upcoming.addAll(board.upcoming());
		}
		return new FeedDtos.ScoresResponse(live, recent, upcoming, Instant.now(clock));
	}
}
