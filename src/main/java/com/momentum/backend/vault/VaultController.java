package com.momentum.backend.vault;

import java.util.UUID;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;

/** End-to-end encrypted password vault. Every call is scoped to the signed-in user. */
@RestController
@RequestMapping("/api/v1/vault")
@Tag(name = "Password vault")
public class VaultController {
	private final VaultService service;

	public VaultController(VaultService service) {
		this.service = service;
	}

	@PostMapping("/sync")
	public VaultDtos.SyncResponse sync(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody VaultDtos.SyncRequest request) {
		return service.sync(userId(jwt), request);
	}

	@GetMapping("/key")
	public VaultDtos.KeyResponse getKey(@AuthenticationPrincipal Jwt jwt) {
		return service.getKey(userId(jwt));
	}

	@PutMapping("/key")
	public VaultDtos.KeyResponse saveKey(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody VaultDtos.KeyRequest request) {
		return service.saveKey(userId(jwt), request);
	}

	private static UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
