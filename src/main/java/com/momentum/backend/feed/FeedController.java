package com.momentum.backend.feed;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.concurrent.TimeUnit;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.momentum.backend.common.ApiException;

/**
 * The Home screen's outside data. These routes hold no user data, so they are open to the app with or
 * without an account; every provider call behind them is cached and capped per day.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Feed")
public class FeedController {
	private final BriefService briefService;
	private final NewsService newsService;
	private final ScoreService scoreService;

	public FeedController(BriefService briefService, NewsService newsService, ScoreService scoreService) {
		this.briefService = briefService;
		this.newsService = newsService;
		this.scoreService = scoreService;
	}

	@GetMapping("/brief")
	@Operation(summary = "Weather now, today's high and air quality from Open-Meteo")
	public ResponseEntity<FeedDtos.BriefResponse> brief(@RequestParam double lat, @RequestParam double lon) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.maxAge(10, TimeUnit.MINUTES))
				.body(briefService.brief(lat, lon));
	}

	@GetMapping("/news")
	@Operation(summary = "Headlines for a topic: for_you, tech, cricket, football or f1")
	public ResponseEntity<FeedDtos.NewsResponse> news(@RequestParam(defaultValue = "for_you") String topic) {
		NewsTopic parsed = NewsTopic.fromKey(topic).orElseThrow(() -> new ApiException(
				HttpStatus.BAD_REQUEST, "INVALID_TOPIC", "topic must be for_you, tech, cricket, football or f1"));
		return ResponseEntity.ok()
				.cacheControl(CacheControl.maxAge(15, TimeUnit.MINUTES))
				.body(newsService.news(parsed));
	}

	@GetMapping("/scores/live")
	@Operation(summary = "Live matches of the followed teams; empty when none is in play")
	public ResponseEntity<FeedDtos.LiveScoresResponse> liveScores() {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.maxAge(1, TimeUnit.MINUTES))
				.body(scoreService.live());
	}

	@GetMapping("/scores/match/{id}")
	@Operation(summary = "One match in detail: scores, toss, venue, scorecard and squads where available")
	public ResponseEntity<FeedDtos.MatchDetail> match(@PathVariable String id) {
		FeedDtos.MatchDetail detail = scoreService.match(id).orElseThrow(() -> new ApiException(
				HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "No match with that id"));
		return ResponseEntity.ok()
				.cacheControl(CacheControl.maxAge(1, TimeUnit.MINUTES))
				.body(detail);
	}

	@GetMapping("/scores")
	@Operation(summary = "Live matches, recent results and upcoming fixtures, followed teams first")
	public ResponseEntity<FeedDtos.ScoresResponse> scores() {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.maxAge(1, TimeUnit.MINUTES))
				.body(scoreService.scores());
	}
}
