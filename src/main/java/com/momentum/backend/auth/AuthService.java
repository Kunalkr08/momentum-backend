package com.momentum.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.security.JwtProperties;
import com.momentum.backend.security.JwtService;

@Service
public class AuthService {
	private static final SecureRandom RANDOM = new SecureRandom();

	private final AppUserRepository users;
	private final RefreshTokenRepository refreshTokens;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final JwtProperties jwtProperties;

	public AuthService(
			AppUserRepository users,
			RefreshTokenRepository refreshTokens,
			PasswordEncoder passwordEncoder,
			JwtService jwtService,
			JwtProperties jwtProperties) {
		this.users = users;
		this.refreshTokens = refreshTokens;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.jwtProperties = jwtProperties;
	}

	@Transactional
	public AuthDtos.TokenResponse register(AuthDtos.RegisterRequest request) {
		String email = normalizeEmail(request.email());
		if (users.existsByEmailAndDeletedAtIsNull(email)) {
			throw ApiException.conflict("EMAIL_IN_USE", "An account with this email already exists");
		}
		AppUser user = users.saveAndFlush(new AppUser(
				email,
				request.displayName().strip(),
				passwordEncoder.encode(request.password())));
		return issueTokens(user);
	}

	@Transactional
	public AuthDtos.TokenResponse login(AuthDtos.LoginRequest request) {
		AppUser user = users.findByEmailAndDeletedAtIsNull(normalizeEmail(request.email()))
				.filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
				.orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
		return issueTokens(user);
	}

	@Transactional
	public AuthDtos.TokenResponse refresh(AuthDtos.RefreshRequest request) {
		Instant now = Instant.now();
		RefreshToken current = refreshTokens.findByTokenHashAndRevokedAtIsNull(hashToken(request.refreshToken()))
				.filter(token -> token.getExpiresAt().isAfter(now))
				.orElseThrow(() -> ApiException.unauthorized("Refresh token is invalid or expired"));
		if (current.getUser().getDeletedAt() != null) {
			throw ApiException.unauthorized("User account is unavailable");
		}
		current.revoke(now);
		return issueTokens(current.getUser());
	}

	@Transactional
	public void logout(AuthDtos.LogoutRequest request) {
		refreshTokens.findByTokenHashAndRevokedAtIsNull(hashToken(request.refreshToken()))
				.ifPresent(token -> token.revoke(Instant.now()));
	}

	@Transactional(readOnly = true)
	public AuthDtos.UserResponse profile(UUID userId) {
		AppUser user = users.findById(userId)
				.filter(candidate -> candidate.getDeletedAt() == null)
				.orElseThrow(() -> ApiException.notFound("User"));
		return toUserResponse(user);
	}

	@Transactional
	public AuthDtos.UserResponse updateProfile(UUID userId, AuthDtos.ProfileUpdateRequest request) {
		AppUser user = users.findById(userId)
				.filter(candidate -> candidate.getDeletedAt() == null)
				.orElseThrow(() -> ApiException.notFound("User"));
		if (request.expectedVersion() != null && request.expectedVersion() != user.getVersion()) {
			throw ApiException.conflict("REVISION_CONFLICT", "The profile has changed; reload it before updating");
		}
		user.setDisplayName(request.displayName().strip());
		return toUserResponse(users.saveAndFlush(user));
	}

	private AuthDtos.TokenResponse issueTokens(AppUser user) {
		Instant now = Instant.now();
		Instant accessExpiresAt = now.plus(jwtProperties.accessTokenTtl());
		String accessToken = jwtService.issueAccessToken(user, now, accessExpiresAt);
		String rawRefreshToken = newRefreshToken();
		Instant refreshExpiresAt = now.plus(jwtProperties.refreshTokenTtl());
		refreshTokens.save(new RefreshToken(user, hashToken(rawRefreshToken), refreshExpiresAt));
		return new AuthDtos.TokenResponse(
				accessToken,
				accessExpiresAt,
				rawRefreshToken,
				refreshExpiresAt,
				toUserResponse(user));
	}

	private static String newRefreshToken() {
		byte[] bytes = new byte[48];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static String hashToken(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is required by the Java runtime", exception);
		}
	}

	private static String normalizeEmail(String email) {
		return email.strip().toLowerCase(java.util.Locale.ROOT);
	}

	private static AuthDtos.UserResponse toUserResponse(AppUser user) {
		return new AuthDtos.UserResponse(
				user.getId(),
				user.getEmail(),
				user.getDisplayName(),
				user.getCreatedAt(),
				user.getVersion());
	}
}
