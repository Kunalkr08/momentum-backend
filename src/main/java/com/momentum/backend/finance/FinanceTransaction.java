package com.momentum.backend.finance;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import com.momentum.backend.finance.FinanceEnums.TransactionSource;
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
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private TransactionSource source = TransactionSource.MANUAL;
	@Column(name = "sms_dedupe_key", length = 160)
	private String smsDedupeKey;
	@Column(name = "custom_title", length = 160)
	private String customTitle;
	@Column(name = "hidden_from_totals", nullable = false)
	private boolean hiddenFromTotals;
	@Column(name = "bank_name", length = 80)
	private String bankName;
	@Column(name = "account_last4", length = 4)
	private String accountLast4;
	@Column(length = 160)
	private String counterparty;
	@Column(name = "reference_number", length = 64)
	private String referenceNumber;
	@Column(name = "sms_sender", length = 32)
	private String smsSender;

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

	/** The SMS identity of a payment and the user's own view of it. */
	public void updateDetails(TransactionSource source, String smsDedupeKey, String customTitle,
			boolean hiddenFromTotals, String bankName, String accountLast4, String counterparty,
			String referenceNumber, String smsSender) {
		this.source = source;
		this.smsDedupeKey = smsDedupeKey;
		this.customTitle = customTitle;
		this.hiddenFromTotals = hiddenFromTotals;
		this.bankName = bankName;
		this.accountLast4 = accountLast4;
		this.counterparty = counterparty;
		this.referenceNumber = referenceNumber;
		this.smsSender = smsSender;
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
	public TransactionSource getSource() { return source; }
	public String getSmsDedupeKey() { return smsDedupeKey; }
	public String getCustomTitle() { return customTitle; }
	public boolean isHiddenFromTotals() { return hiddenFromTotals; }
	public String getBankName() { return bankName; }
	public String getAccountLast4() { return accountLast4; }
	public String getCounterparty() { return counterparty; }
	public String getReferenceNumber() { return referenceNumber; }
	public String getSmsSender() { return smsSender; }
}
