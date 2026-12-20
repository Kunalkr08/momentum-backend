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
	@Column(name = "import_key", length = 160)
	private String importKey;
	@Column(name = "custom_title", length = 160)
	private String customTitle;
	@Column(name = "hidden_from_totals", nullable = false)
	private boolean hiddenFromTotals;
	@Column(name = "bank_name", length = 80)
	private String bankName;
	@Column(name = "account_last4", length = 4)
	private String accountLast4;
	@Column(length = 160)
	private String payee;
	@Column(length = 128)
	private String vpa;
	@Column(name = "reference_number", length = 64)
	private String referenceNumber;
	@Column(length = 512)
	private String narration;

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

	/** Where an imported payment came from, and the user's own view of it. */
	public void updateDetails(TransactionSource source, String importKey, String customTitle,
			boolean hiddenFromTotals, String bankName, String accountLast4, String payee, String vpa,
			String referenceNumber, String narration) {
		this.source = source;
		this.importKey = importKey;
		this.customTitle = customTitle;
		this.hiddenFromTotals = hiddenFromTotals;
		this.bankName = bankName;
		this.accountLast4 = accountLast4;
		this.payee = payee;
		this.vpa = vpa;
		this.referenceNumber = referenceNumber;
		this.narration = narration;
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
	public String getImportKey() { return importKey; }
	public String getCustomTitle() { return customTitle; }
	public boolean isHiddenFromTotals() { return hiddenFromTotals; }
	public String getBankName() { return bankName; }
	public String getAccountLast4() { return accountLast4; }
	public String getPayee() { return payee; }
	public String getVpa() { return vpa; }
	public String getReferenceNumber() { return referenceNumber; }
	public String getNarration() { return narration; }
}
