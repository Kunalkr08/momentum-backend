package com.momentum.backend.finance;

import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import com.momentum.backend.finance.FinanceEnums.TransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "finance_category")
public class FinanceCategory extends OwnedRecord {
	@Column(nullable = false, length = 80)
	private String name;
	@Column(name = "icon_name", nullable = false, length = 80)
	private String iconName;
	@Column(name = "color_hex", nullable = false, length = 9)
	private String colorHex;
	@Column(name = "sort_order", nullable = false)
	private int sortOrder;
	@Enumerated(EnumType.STRING)
	@Column(name = "transaction_type", nullable = false, length = 16)
	private TransactionType transactionType;
	@Column(name = "is_custom", nullable = false)
	private boolean custom;

	protected FinanceCategory() {
	}

	public FinanceCategory(UUID id, UUID userId, String name, String iconName, String colorHex,
			int sortOrder, TransactionType transactionType, boolean custom) {
		super(id, userId);
		update(name, iconName, colorHex, sortOrder, transactionType, custom);
	}

	public void update(String name, String iconName, String colorHex, int sortOrder,
			TransactionType transactionType, boolean custom) {
		this.name = name;
		this.iconName = iconName;
		this.colorHex = colorHex;
		this.sortOrder = sortOrder;
		this.transactionType = transactionType;
		this.custom = custom;
	}

	public String getName() { return name; }
	public String getIconName() { return iconName; }
	public String getColorHex() { return colorHex; }
	public int getSortOrder() { return sortOrder; }
	public TransactionType getTransactionType() { return transactionType; }
	public boolean isCustom() { return custom; }
}
