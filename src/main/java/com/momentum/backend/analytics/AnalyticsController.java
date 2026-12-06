package com.momentum.backend.analytics;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics")
public class AnalyticsController {
	private final AnalyticsService service;

	public AnalyticsController(AnalyticsService service) {
		this.service = service;
	}

	@GetMapping("/overview")
	@Operation(summary = "Summarize habit completion, activity, and finance for a date range")
	public AnalyticsDtos.Overview overview(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam LocalDate fromDateKey,
			@RequestParam LocalDate toDateKey,
			@RequestParam(defaultValue = "UTC") String timeZoneId) {
		return service.overview(UUID.fromString(jwt.getSubject()), fromDateKey, toDateKey, timeZoneId);
	}
}
