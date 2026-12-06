package com.momentum.backend.security;

import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

@Configuration
class JwtConfiguration {

	@Bean
	SecretKey jwtSecretKey(JwtProperties properties) {
		if (properties.secretBase64() == null || properties.secretBase64().isBlank()) {
			throw new IllegalStateException("JWT_SECRET_BASE64 must be configured");
		}
		byte[] keyBytes;
		try {
			keyBytes = Base64.getDecoder().decode(properties.secretBase64());
		} catch (IllegalArgumentException exception) {
			throw new IllegalStateException("JWT_SECRET_BASE64 must be valid Base64", exception);
		}
		if (keyBytes.length < 32) {
			throw new IllegalStateException("JWT_SECRET_BASE64 must decode to at least 32 bytes");
		}
		return new SecretKeySpec(keyBytes, "HmacSHA256");
	}

	@Bean
	JwtEncoder jwtEncoder(SecretKey secretKey) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
	}

	@Bean
	JwtDecoder jwtDecoder(SecretKey secretKey, JwtProperties properties) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey)
				.macAlgorithm(MacAlgorithm.HS256)
				.build();
		OAuth2TokenValidator<org.springframework.security.oauth2.jwt.Jwt> tokenTypeValidator =
				new JwtClaimValidator<>("token_type", "access"::equals);
		OAuth2TokenValidator<org.springframework.security.oauth2.jwt.Jwt> subjectValidator = jwt -> {
			try {
				java.util.UUID.fromString(jwt.getSubject());
				return OAuth2TokenValidatorResult.success();
			} catch (RuntimeException exception) {
				return OAuth2TokenValidatorResult.failure(
						new OAuth2Error("invalid_token", "Subject must be a UUID", null));
			}
		};
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
				JwtValidators.createDefaultWithIssuer(properties.issuer()), tokenTypeValidator, subjectValidator));
		return decoder;
	}
}
