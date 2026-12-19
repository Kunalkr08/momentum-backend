package com.momentum.backend.finance;

public final class FinanceEnums {
	private FinanceEnums() {
	}

	public enum TransactionType {
		EXPENSE, INCOME
	}

	/**
	 * MANUAL: typed into the app. CSV_IMPORT: imported on the phone from a bank statement.
	 * SMS: read from a bank SMS by a test build of the app; accepted like CSV_IMPORT.
	 */
	public enum TransactionSource {
		MANUAL, CSV_IMPORT, SMS;

		public boolean isImported() {
			return this != MANUAL;
		}
	}
}
