package com.momentum.backend.activity;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/activity")
@Tag(name = "Activity")
public class ActivityController {
	private final ActivityService service;

	public ActivityController(ActivityService service) {
		this.service = service;
	}

	@GetMapping("/{dateKey}")
	public ActivityDtos.SummaryResponse get(
			@AuthenticationPrincipal Jwt jwt, @PathVariable LocalDate dateKey) {
		return service.get(userId(jwt), dateKey);
	}

	@GetMapping
	public List<ActivityDtos.SummaryResponse> history(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam LocalDate from,
			@RequestParam LocalDate to) {
		return service.history(userId(jwt), from, to);
	}

	@PutMapping("/{dateKey}")
	@Operation(summary = "Upload or replace a daily activity summary; never adds different data sources")
	public ActivityDtos.SummaryResponse upsert(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable LocalDate dateKey,
			@Valid @RequestBody ActivityDtos.SummaryRequest request) {
		return service.upsert(userId(jwt), dateKey, request);
	}

	@DeleteMapping("/{dateKey}")
	public org.springframework.http.ResponseEntity<Void> delete(
			@AuthenticationPrincipal Jwt jwt, @PathVariable LocalDate dateKey) {
		service.delete(userId(jwt), dateKey);
		return org.springframework.http.ResponseEntity.noContent().build();
	}

	@GetMapping("/settings")
	public ActivityDtos.SettingsResponse settings(@AuthenticationPrincipal Jwt jwt) {
		return service.settings(userId(jwt));
	}

	@PutMapping("/settings")
	public ActivityDtos.SettingsResponse updateSettings(
			@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ActivityDtos.SettingsRequest request) {
		return service.updateSettings(userId(jwt), request);
	}

	@GetMapping("/stats")
	public ActivityDtos.StatisticsResponse statistics(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam LocalDate from,
			@RequestParam LocalDate to) {
		return service.statistics(userId(jwt), from, to);
	}

	private static UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
