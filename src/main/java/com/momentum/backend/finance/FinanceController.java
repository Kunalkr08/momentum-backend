package com.momentum.backend.finance;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.momentum.backend.finance.FinanceEnums.TransactionType;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Finance")
public class FinanceController {
	private final FinanceService service;

	public FinanceController(FinanceService service) {
		this.service = service;
	}

	@GetMapping("/finance/categories")
	public List<FinanceDtos.CategoryResponse> categories(@AuthenticationPrincipal Jwt jwt) {
		return service.categories(userId(jwt));
	}

	@PostMapping("/finance/categories")
	public ResponseEntity<FinanceDtos.CategoryResponse> createCategory(
			@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FinanceDtos.CategoryRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.saveCategory(userId(jwt), null, request));
	}

	@PutMapping("/finance/categories/{id}")
	public FinanceDtos.CategoryResponse updateCategory(
			@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody FinanceDtos.CategoryRequest request) {
		return service.saveCategory(userId(jwt), id, request);
	}

	@DeleteMapping("/finance/categories/{id}")
	public ResponseEntity<Void> deleteCategory(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		service.deleteCategory(userId(jwt), id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/transactions")
	public List<FinanceDtos.TransactionResponse> transactions(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam long fromEpochMillis,
			@RequestParam long toEpochMillis,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) TransactionType type,
			@RequestParam(required = false) UUID categoryId) {
		return service.transactions(userId(jwt), fromEpochMillis, toEpochMillis, search, type, categoryId);
	}

	@PostMapping("/transactions")
	public ResponseEntity<FinanceDtos.TransactionResponse> createTransaction(
			@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FinanceDtos.TransactionRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.saveTransaction(userId(jwt), null, request));
	}

	@PutMapping("/transactions/{id}")
	public FinanceDtos.TransactionResponse updateTransaction(
			@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody FinanceDtos.TransactionRequest request) {
		return service.saveTransaction(userId(jwt), id, request);
	}

	@DeleteMapping("/transactions/{id}")
	public ResponseEntity<Void> deleteTransaction(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		service.deleteTransaction(userId(jwt), id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/budgets")
	public List<FinanceDtos.BudgetResponse> budgets(
			@AuthenticationPrincipal Jwt jwt, @RequestParam String monthKey) {
		return service.budgets(userId(jwt), monthKey);
	}

	@PutMapping("/budgets")
	public FinanceDtos.BudgetResponse saveBudget(
			@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FinanceDtos.BudgetRequest request) {
		return service.saveBudget(userId(jwt), request);
	}

	@DeleteMapping("/budgets/{id}")
	public ResponseEntity<Void> deleteBudget(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		service.deleteBudget(userId(jwt), id);
		return ResponseEntity.noContent().build();
	}

	private static UUID userId(Jwt jwt) {
		return UUID.fromString(jwt.getSubject());
	}
}
