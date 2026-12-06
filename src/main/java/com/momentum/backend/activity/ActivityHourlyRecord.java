package com.momentum.backend.activity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "activity_hourly", uniqueConstraints = @UniqueConstraint(
		name = "uq_activity_hourly_user_date_hour",
		columnNames = { "user_id", "date_key", "hour_start" }))
public class ActivityHourlyRecord {
	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;
	@Column(name = "user_id", nullable = false, updatable = false)
	private UUID userId;
	@Column(name = "date_key", nullable = false)
	private LocalDate dateKey;
	@Column(name = "hour_start", nullable = false)
	private Instant hourStart;
	@Column(nullable = false)
	private long steps;

	protected ActivityHourlyRecord() {
	}

	public ActivityHourlyRecord(UUID userId, LocalDate dateKey, Instant hourStart, long steps) {
		this.userId = userId;
		this.dateKey = dateKey;
		this.hourStart = hourStart;
		this.steps = steps;
	}

	public Instant getHourStart() { return hourStart; }
	public long getSteps() { return steps; }
}
