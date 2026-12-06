package com.momentum.backend.finance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import com.momentum.backend.finance.FinanceEnums.TransactionType;

public interface FinanceCategoryRepository extends JpaRepository<FinanceCategory, UUID> {
	List<FinanceCategory> findAllByUserIdAndDeletedAtIsNullOrderByTransactionTypeAscSortOrderAscNameAsc(UUID userId);
	Optional<FinanceCategory> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);
}
