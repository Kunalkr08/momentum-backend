package com.momentum.backend.common;

import java.time.Instant;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ApiError> handleApiException(ApiException exception) {
		return response(exception.status(), exception.code(), exception.getMessage(), List.of());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
		List<ApiError.FieldViolation> violations = exception.getBindingResult().getFieldErrors().stream()
				.map(error -> new ApiError.FieldViolation(error.getField(), error.getDefaultMessage()))
				.toList();
		return response(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed", violations);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ApiError> handleUnreadableBody() {
		return response(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Request body is malformed or contains an invalid value", List.of());
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	ResponseEntity<ApiError> handleConstraintViolation() {
		return response(HttpStatus.CONFLICT, "CONSTRAINT_CONFLICT", "The request conflicts with existing data", List.of());
	}

	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<ApiError> handleAccessDenied() {
		return response(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access is not permitted", List.of());
	}

	private ResponseEntity<ApiError> response(
			HttpStatus status,
			String code,
			String message,
			List<ApiError.FieldViolation> violations) {
		return ResponseEntity.status(status).body(
				new ApiError(Instant.now(), status.value(), code, message, violations));
	}
}
