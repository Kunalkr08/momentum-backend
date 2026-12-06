package com.momentum.backend.habits;

import java.util.UUID;
import com.momentum.backend.common.OwnedRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "habit_category")
public class HabitCategory extends OwnedRecord {
	@Column(nullable = false, length = 80)
	private String name;
	@Column(name = "icon_name", nullable = false, length = 80)
	private String iconName;
	@Column(name = "color_hex", nullable = false, length = 9)
	private String colorHex;
	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	protected HabitCategory() {
	}

	public HabitCategory(UUID id, UUID userId, String name, String iconName, String colorHex, int sortOrder) {
		super(id, userId);
		this.name = name;
		this.iconName = iconName;
		this.colorHex = colorHex;
		this.sortOrder = sortOrder;
	}

	public void update(String name, String iconName, String colorHex, int sortOrder) {
		this.name = name;
		this.iconName = iconName;
		this.colorHex = colorHex;
		this.sortOrder = sortOrder;
	}

	public String getName() { return name; }
	public String getIconName() { return iconName; }
	public String getColorHex() { return colorHex; }
	public int getSortOrder() { return sortOrder; }
}
