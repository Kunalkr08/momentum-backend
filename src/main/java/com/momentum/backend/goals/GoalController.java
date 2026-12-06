package com.momentum.backend.goals;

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
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/goals")
@Tag(name = "Goals")
public class GoalController {
	private final GoalService service;

	public GoalController(GoalService service) {
		this.service = service;
	}

	@GetMapping
	public List<GoalDtos.GoalResponse> list(@AuthenticationPrincipal Jwt jwt) {
		return service.list(userId(jwt));
	}

	@GetMapping("/{id}")
	public GoalDtos.GoalResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		return service.get(userId(jwt), id);
	}

	@PostMapping
	public ResponseEntity<GoalDtos.GoalResponse> create(
			@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GoalDtos.GoalRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.save(userId(jwt), null, request));
	}

	@PutMapping("/{id}")
	public GoalDtos.GoalResponse update(
			@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody GoalDtos.GoalRequest request) {
		return service.save(userId(jwt), id, request);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		service.delete(userId(jwt), id);
		return ResponseEntity.noContent().build();
	}

	private static UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
