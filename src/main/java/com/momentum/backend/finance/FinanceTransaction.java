package com.momentum.backend.finance;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import com.momentum.backend.finance.FinanceEnums.TransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "finance_transaction")
public class FinanceTransaction extends OwnedRecord {
	@Column(name = "amount_inr", nullable = false, precision = 19, scale = 2)
	private BigDecimal amountInr;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private TransactionType type;
	@Column(name = "category_id")
	private UUID categoryId;
	@Column(nullable = false, length = 160)
	private String merchant;
	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;
	@Column(name = "payment_method", nullable = false, length = 64)
	private String paymentMethod;
	@Column(name = "is_recurring", nullable = false)
	private boolean recurring;
	@Column(nullable = false, columnDefinition = "text")
	private String note;
	@Column(name = "currency_code", nullable = false, length = 3)
	private String currencyCode;

	protected FinanceTransaction() {
	}

	public FinanceTransaction(UUID id, UUID userId, BigDecimal amountInr, TransactionType type,
			UUID categoryId, String merchant, Instant occurredAt, String paymentMethod,
			boolean recurring, String note, String currencyCode) {
		super(id, userId);
		update(amountInr, type, categoryId, merchant, occurredAt, paymentMethod, recurring, note, currencyCode);
	}

	public void update(BigDecimal amountInr, TransactionType type, UUID categoryId, String merchant,
			Instant occurredAt, String paymentMethod, boolean recurring, String note, String currencyCode) {
		this.amountInr = amountInr;
		this.type = type;
		this.categoryId = categoryId;
		this.merchant = merchant;
		this.occurredAt = occurredAt;
		this.paymentMethod = paymentMethod;
		this.recurring = recurring;
		this.note = note;
		this.currencyCode = currencyCode;
	}

	public BigDecimal getAmountInr() { return amountInr; }
	public TransactionType getType() { return type; }
	public UUID getCategoryId() { return categoryId; }
	public String getMerchant() { return merchant; }
	public Instant getOccurredAt() { return occurredAt; }
	public String getPaymentMethod() { return paymentMethod; }
	public boolean isRecurring() { return recurring; }
	public String getNote() { return note; }
	public String getCurrencyCode() { return currencyCode; }
}
