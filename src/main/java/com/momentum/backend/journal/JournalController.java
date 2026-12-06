package com.momentum.backend.journal;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/journal")
@Tag(name = "Journal")
public class JournalController {
	private final JournalService service;

	public JournalController(JournalService service) {
		this.service = service;
	}

	@GetMapping
	public List<JournalDtos.JournalResponse> list(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam LocalDate from,
			@RequestParam LocalDate to) {
		return service.list(userId(jwt), from, to);
	}

	@GetMapping("/{dateKey}")
	public JournalDtos.JournalResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable LocalDate dateKey) {
		return service.get(userId(jwt), dateKey);
	}

	@PutMapping("/{dateKey}")
	public ResponseEntity<JournalDtos.JournalResponse> save(
			@AuthenticationPrincipal Jwt jwt,
			@PathVariable LocalDate dateKey,
			@Valid @RequestBody JournalDtos.JournalRequest request) {
		return ResponseEntity.status(HttpStatus.OK).body(service.save(userId(jwt), dateKey, request));
	}

	@DeleteMapping("/{dateKey}")
	public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable LocalDate dateKey) {
		service.delete(userId(jwt), dateKey);
		return ResponseEntity.noContent().build();
	}

	private static UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
