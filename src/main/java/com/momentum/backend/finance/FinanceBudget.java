package com.momentum.backend.finance;

import java.math.BigDecimal;
import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "finance_budget")
public class FinanceBudget extends OwnedRecord {
	@Column(name = "category_id", nullable = false)
	private UUID categoryId;
	@Column(name = "month_key", nullable = false, length = 7)
	private String monthKey;
	@Column(name = "limit_inr", nullable = false, precision = 19, scale = 2)
	private BigDecimal limitInr;
	@Column(name = "warning_percent", nullable = false)
	private int warningPercent;

	protected FinanceBudget() {
	}

	public FinanceBudget(UUID id, UUID userId, UUID categoryId, String monthKey,
			BigDecimal limitInr, int warningPercent) {
		super(id, userId);
		update(categoryId, monthKey, limitInr, warningPercent);
	}

	public void update(UUID categoryId, String monthKey, BigDecimal limitInr, int warningPercent) {
		this.categoryId = categoryId;
		this.monthKey = monthKey;
		this.limitInr = limitInr;
		this.warningPercent = warningPercent;
	}

	public UUID getCategoryId() { return categoryId; }
	public String getMonthKey() { return monthKey; }
	public BigDecimal getLimitInr() { return limitInr; }
	public int getWarningPercent() { return warningPercent; }
}
