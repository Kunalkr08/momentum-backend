package com.momentum.backend.finance;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.momentum.backend.finance.FinanceEnums.TransactionType;

public interface FinanceTransactionRepository extends JpaRepository<FinanceTransaction, UUID> {
	@Query("""
		select t from FinanceTransaction t
		where t.userId = :userId and t.deletedAt is null
		  and t.occurredAt >= :from and t.occurredAt < :to
		  and (:type is null or t.type = :type)
		  and (:categoryId is null or t.categoryId = :categoryId)
		  and (:search = '' or lower(t.merchant) like lower(concat('%', :search, '%'))
		       or lower(t.note) like lower(concat('%', :search, '%'))
		       or lower(coalesce(t.customTitle, '')) like lower(concat('%', :search, '%')))
		order by t.occurredAt desc
		""")
	List<FinanceTransaction> search(
			@Param("userId") UUID userId,
			@Param("from") Instant from,
			@Param("to") Instant to,
			@Param("type") TransactionType type,
			@Param("categoryId") UUID categoryId,
			@Param("search") String search);

	Optional<FinanceTransaction> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

	Optional<FinanceTransaction> findByUserIdAndSmsDedupeKeyAndDeletedAtIsNull(UUID userId, String smsDedupeKey);
}
