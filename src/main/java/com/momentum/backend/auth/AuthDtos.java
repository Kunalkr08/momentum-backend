package com.momentum.backend.auth;

import java.time.Instant;
import java.util.UUID;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
	private AuthDtos() {
	}

	public record RegisterRequest(
			@NotBlank @Email @Size(max = 320) String email,
			@NotBlank @Size(min = 10, max = 72) String password,
			@NotBlank @Size(min = 1, max = 100) String displayName) {
	}

	public record LoginRequest(
			@NotBlank @Email @Size(max = 320) String email,
			@NotBlank @Size(max = 72) String password) {
	}

	public record RefreshRequest(@NotBlank String refreshToken) {
	}

	public record LogoutRequest(@NotBlank String refreshToken) {
	}

	public record ProfileUpdateRequest(
			@NotBlank @Size(min = 1, max = 100) String displayName,
			Long expectedVersion) {
	}

	public record UserResponse(UUID id, String email, String displayName, Instant createdAt, long version) {
	}

	public record TokenResponse(
			String accessToken,
			Instant accessTokenExpiresAt,
			String refreshToken,
			Instant refreshTokenExpiresAt,
			UserResponse user) {
	}
}
