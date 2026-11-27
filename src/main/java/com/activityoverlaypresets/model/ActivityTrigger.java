package com.activityoverlaypresets.model;

import lombok.Getter;

@Getter
public enum ActivityTrigger
{
	MANUAL_ONLY("Manual Only", 0),
	WILDERNESS("Wilderness", 100),
	BOSS_OR_RAID("Boss / Raid", 90),
	ON_SLAYER_TASK("Active Slayer Task", 70),
	AT_BANK_OR_GE("Bank / Grand Exchange", 55),
	HAS_CLUE_SCROLL("Clue Scroll in Inventory", 45),
	SKILLING_IDLE("Skilling / Free Roam", 20);

	private final String displayName;
	private final int priority;

	ActivityTrigger(String displayName, int priority)
	{
		this.displayName = displayName;
		this.priority = priority;
	}

	@Override
	public String toString()
	{
		return displayName;
	}
}
