package com.momentum.backend.feed;

import java.util.List;

/** One sport's source of live matches for the followed teams. */
interface LiveScoreProvider {
	/** Matches in play now; empty when none is. Never throws: a provider that fails returns what it last knew. */
	List<FeedDtos.LiveMatch> liveMatches(List<String> followedTeams);

	/** Live matches, recent results and upcoming fixtures, followed teams first. Never throws. */
	default FeedDtos.ScoreBoard scores(List<String> followedTeams) {
		return FeedDtos.ScoreBoard.EMPTY;
	}
}
