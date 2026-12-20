package com.momentum.backend.feed;

import java.util.List;
import org.springframework.stereotype.Component;

/** Placeholder until a football provider is chosen: same shape as cricket, never live. */
@Component
class FootballScoreProvider implements LiveScoreProvider {
	@Override
	public List<FeedDtos.LiveMatch> liveMatches(List<String> followedTeams) {
		return List.of();
	}
}
