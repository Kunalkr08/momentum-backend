package com.momentum.backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.momentum.backend.common.ApiException;
import com.momentum.backend.security.JwtProperties;
import com.momentum.backend.security.JwtService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
	@Mock
	private AppUserRepository users;
	@Mock
	private RefreshTokenRepository refreshTokens;
	@Mock
	private PasswordEncoder passwordEncoder;
	@Mock
	private JwtService jwtService;

	private AuthService service;

	@BeforeEach
	void setUp() {
		service = new AuthService(users, refreshTokens, passwordEncoder, jwtService,
				new JwtProperties("issuer", "c2VjcmV0", Duration.ofMinutes(15), Duration.ofDays(30)));
	}

	@Test
	void registerNormalizesEmailAndReturnsRotatableCredentials() {
		when(users.existsByEmailAndDeletedAtIsNull("person@example.com")).thenReturn(false);
		when(passwordEncoder.encode("long-enough-password")).thenReturn("bcrypt-hash");
		when(users.saveAndFlush(any(AppUser.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(refreshTokens.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(jwtService.issueAccessToken(any(), any(), any())).thenReturn("signed-access-token");

		AuthDtos.TokenResponse response = service.register(new AuthDtos.RegisterRequest(
				" Person@Example.com ", "long-enough-password", "Momentum user"));

		assertEquals("signed-access-token", response.accessToken());
		assertNotNull(response.refreshToken());
		ArgumentCaptor<AppUser> user = ArgumentCaptor.forClass(AppUser.class);
		verify(users).saveAndFlush(user.capture());
		assertEquals("person@example.com", user.getValue().getEmail());
		assertEquals("bcrypt-hash", user.getValue().getPasswordHash());
	}

	@Test
	void registerRejectsAnExistingEmailWithoutEncodingPassword() {
		when(users.existsByEmailAndDeletedAtIsNull("person@example.com")).thenReturn(true);

		ApiException exception = assertThrows(ApiException.class,
				() -> service.register(new AuthDtos.RegisterRequest(
						"person@example.com", "long-enough-password", "Momentum user")));

		assertEquals("EMAIL_IN_USE", exception.code());
		verify(passwordEncoder, never()).encode(any());
		verify(users, never()).saveAndFlush(any());
	}
}
