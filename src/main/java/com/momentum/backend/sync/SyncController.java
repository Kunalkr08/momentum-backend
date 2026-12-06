package com.momentum.backend.sync;

import java.util.UUID;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/sync")
@Tag(name = "Synchronization")
public class SyncController {
	private final SyncService service;

	public SyncController(SyncService service) {
		this.service = service;
	}

	@PostMapping
	@Operation(summary = "Upload pending mutations and fetch changes after a user-scoped cursor")
	public SyncDtos.SyncResponse synchronize(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody SyncDtos.SyncRequest request) {
		return service.synchronize(UUID.fromString(jwt.getSubject()), request);
	}
}
