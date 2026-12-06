package com.momentum.backend.finance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinanceBudgetRepository extends JpaRepository<FinanceBudget, UUID> {
	List<FinanceBudget> findAllByUserIdAndMonthKeyAndDeletedAtIsNullOrderByCategoryIdAsc(UUID userId, String monthKey);
	Optional<FinanceBudget> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
	Optional<FinanceBudget> findByUserIdAndCategoryIdAndMonthKeyAndDeletedAtIsNull(
			UUID userId, UUID categoryId, String monthKey);
}
