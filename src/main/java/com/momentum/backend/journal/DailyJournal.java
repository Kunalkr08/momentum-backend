package com.momentum.backend.journal;

import java.time.LocalDate;
import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "daily_journal")
public class DailyJournal extends OwnedRecord {
	@Column(name = "date_key", nullable = false)
	private LocalDate dateKey;
	@Column
	private Integer mood;
	@Column(nullable = false, columnDefinition = "text")
	private String body;

	protected DailyJournal() {
	}

	public DailyJournal(UUID id, UUID userId, LocalDate dateKey, Integer mood, String body) {
		super(id, userId);
		update(mood, body);
		this.dateKey = dateKey;
	}

	public void update(Integer mood, String body) {
		this.mood = mood;
		this.body = body;
	}

	public LocalDate getDateKey() { return dateKey; }
	public Integer getMood() { return mood; }
	public String getBody() { return body; }
}
