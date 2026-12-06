package com.momentum.backend.habits;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Habits")
public class HabitController {
	private final HabitService service;

	public HabitController(HabitService service) {
		this.service = service;
	}

	@GetMapping("/categories")
	@Operation(summary = "List habit categories for the current user")
	public List<HabitDtos.CategoryResponse> categories(@AuthenticationPrincipal Jwt jwt) {
		return service.categories(userId(jwt));
	}

	@PostMapping("/categories")
	public ResponseEntity<HabitDtos.CategoryResponse> createCategory(
			@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody HabitDtos.CategoryRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.saveCategory(userId(jwt), null, request));
	}

	@PutMapping("/categories/{id}")
	public HabitDtos.CategoryResponse updateCategory(
			@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody HabitDtos.CategoryRequest request) {
		return service.saveCategory(userId(jwt), id, request);
	}

	@DeleteMapping("/categories/{id}")
	public ResponseEntity<Void> deleteCategory(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		service.deleteCategory(userId(jwt), id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/habits")
	@Operation(summary = "List habits")
	public List<HabitDtos.HabitResponse> habits(
			@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "false") boolean includeArchived) {
		return service.habits(userId(jwt), includeArchived);
	}

	@GetMapping("/habits/{id}")
	public HabitDtos.HabitResponse habit(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return service.habit(userId(jwt), id);
	}

	@PostMapping("/habits")
	public ResponseEntity<HabitDtos.HabitResponse> createHabit(
			@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody HabitDtos.HabitRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.saveHabit(userId(jwt), null, request));
	}

	@PutMapping("/habits/{id}")
	public HabitDtos.HabitResponse updateHabit(
			@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody HabitDtos.HabitRequest request) {
		return service.saveHabit(userId(jwt), id, request);
	}

	@DeleteMapping("/habits/{id}")
	public ResponseEntity<Void> deleteHabit(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		service.deleteHabit(userId(jwt), id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/habit-logs")
	public List<HabitDtos.HabitLogResponse> logs(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam LocalDate fromDateKey,
			@RequestParam LocalDate toDateKey,
			@RequestParam(required = false) UUID habitId) {
		return service.logs(userId(jwt), fromDateKey, toDateKey, habitId);
	}

	@PostMapping("/habit-logs")
	public HabitDtos.HabitLogResponse saveLog(
			@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody HabitDtos.HabitLogRequest request) {
		return service.saveLog(userId(jwt), request);
	}

	@DeleteMapping("/habit-logs/{id}")
	public ResponseEntity<Void> deleteLog(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		service.deleteLog(userId(jwt), id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/habits/{habitId}/reminders")
	public List<HabitDtos.ReminderResponse> reminders(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID habitId) {
		return service.reminders(userId(jwt), habitId);
	}

	@PostMapping("/habits/{habitId}/reminders")
	public ResponseEntity<HabitDtos.ReminderResponse> createReminder(
			@AuthenticationPrincipal Jwt jwt, @PathVariable UUID habitId,
			@Valid @RequestBody HabitDtos.ReminderRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(service.saveReminder(userId(jwt), habitId, null, request));
	}

	@PutMapping("/habits/{habitId}/reminders/{reminderId}")
	public HabitDtos.ReminderResponse updateReminder(
			@AuthenticationPrincipal Jwt jwt, @PathVariable UUID habitId, @PathVariable UUID reminderId,
			@Valid @RequestBody HabitDtos.ReminderRequest request) {
		return service.saveReminder(userId(jwt), habitId, reminderId, request);
	}

	@DeleteMapping("/habits/{habitId}/reminders/{reminderId}")
	public ResponseEntity<Void> deleteReminder(
			@AuthenticationPrincipal Jwt jwt, @PathVariable UUID habitId, @PathVariable UUID reminderId) {
		service.deleteReminder(userId(jwt), habitId, reminderId);
		return ResponseEntity.noContent().build();
	}

	private static UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
