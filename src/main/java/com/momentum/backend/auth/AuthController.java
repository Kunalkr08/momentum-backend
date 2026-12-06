package com.momentum.backend.auth;

import java.util.UUID;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication")
public class AuthController {
	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	@Operation(summary = "Register a new user")
	public ResponseEntity<AuthDtos.TokenResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
	}

	@PostMapping("/login")
	@Operation(summary = "Authenticate with email and password")
	public AuthDtos.TokenResponse login(@Valid @RequestBody AuthDtos.LoginRequest request) {
		return authService.login(request);
	}

	@PostMapping("/refresh")
	@Operation(summary = "Rotate the refresh token and issue a new access token")
	public AuthDtos.TokenResponse refresh(@Valid @RequestBody AuthDtos.RefreshRequest request) {
		return authService.refresh(request);
	}

	@PostMapping("/logout")
	@Operation(summary = "Revoke a refresh token")
	public ResponseEntity<Void> logout(@Valid @RequestBody AuthDtos.LogoutRequest request) {
		authService.logout(request);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/me")
	@Operation(summary = "Get the authenticated user's profile")
	public AuthDtos.UserResponse me(@AuthenticationPrincipal Jwt jwt) {
		return authService.profile(UUID.fromString(jwt.getSubject()));
	}

	@org.springframework.web.bind.annotation.PutMapping("/me")
	@Operation(summary = "Update the authenticated user's display name")
	public AuthDtos.UserResponse updateMe(
			@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody AuthDtos.ProfileUpdateRequest request) {
		return authService.updateProfile(UUID.fromString(jwt.getSubject()), request);
	}
}
