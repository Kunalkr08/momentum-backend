package com.momentum.backend.goals;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import com.momentum.backend.goals.GoalEnums.GoalStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "goal")
public class Goal extends OwnedRecord {
	@Column(nullable = false, length = 160)
	private String title;
	@Column(nullable = false, columnDefinition = "text")
	private String description;
	@Column(name = "start_date", nullable = false)
	private LocalDate startDate;
	@Column(name = "target_date")
	private LocalDate targetDate;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private GoalStatus status;
	@ElementCollection
	@CollectionTable(name = "goal_habit", joinColumns = @JoinColumn(name = "goal_id"))
	@Column(name = "habit_id", nullable = false)
	private Set<UUID> linkedHabitIds = new HashSet<>();

	protected Goal() {
	}

	public Goal(UUID id, UUID userId, String title, String description, LocalDate startDate,
			LocalDate targetDate, GoalStatus status, Set<UUID> linkedHabitIds) {
		super(id, userId);
		update(title, description, startDate, targetDate, status, linkedHabitIds);
	}

	public void update(String title, String description, LocalDate startDate, LocalDate targetDate,
			GoalStatus status, Set<UUID> linkedHabitIds) {
		this.title = title;
		this.description = description;
		this.startDate = startDate;
		this.targetDate = targetDate;
		this.status = status;
		this.linkedHabitIds.clear();
		this.linkedHabitIds.addAll(linkedHabitIds);
	}

	public String getTitle() { return title; }
	public String getDescription() { return description; }
	public LocalDate getStartDate() { return startDate; }
	public LocalDate getTargetDate() { return targetDate; }
	public GoalStatus getStatus() { return status; }
	public Set<UUID> getLinkedHabitIds() { return Set.copyOf(linkedHabitIds); }
}
