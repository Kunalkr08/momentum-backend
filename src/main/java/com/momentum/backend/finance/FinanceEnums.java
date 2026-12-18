package com.momentum.backend.finance;

public final class FinanceEnums {
	private FinanceEnums() {
	}

	public enum TransactionType {
		EXPENSE, INCOME
	}

	/** MANUAL: typed into the app. SMS: read on the phone from a bank transaction message. */
	public enum TransactionSource {
		MANUAL, SMS
	}
}
