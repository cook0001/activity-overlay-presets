package com.activityoverlaypresets;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;

@ConfigGroup("activityoverlaypresets")
public interface ActivityOverlayPresetsConfig extends Config
{
	enum HudVisibility
	{
		ALWAYS("Always"),
		ACTIVE_ONLY("When preset active"),
		HIDDEN("Hidden");

		private final String label;

		HudVisibility(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	@ConfigSection(
		name = "HUD & Notifications",
		description = "Configure the on-screen preset pill and status messages",
		position = 0
	)
	String hudSection = "hudSection";

	@ConfigSection(
		name = "Auto-Switch",
		description = "Automatically switch presets based on Wilderness, Boss/Raids, Slayer, Bank/GE, or Clues",
		position = 1
	)
	String autoSection = "autoSection";

	@ConfigSection(
		name = "Hotkeys",
		description = "Optional keyboard shortcuts to switch, cycle, toggle Minimal, or revert presets",
		position = 2
	)
	String hotkeySection = "hotkeySection";

	@ConfigItem(
		keyName = "hudVisibility",
		name = "HUD pill visibility",
		description = "When to show the compact on-screen preset indicator (right-click it to switch or revert)",
		section = hudSection,
		position = 0
	)
	default HudVisibility hudVisibility()
	{
		return HudVisibility.ALWAYS;
	}

	@ConfigItem(
		keyName = "showAutoStatusOnHud",
		name = "Show auto-switch status on HUD",
		description = "Display whether Auto-Switch is On or Paused inside the HUD pill",
		section = hudSection,
		position = 1
	)
	default boolean showAutoStatusOnHud()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showChatNotification",
		name = "Chat notification on switch",
		description = "Print a brief game chat line whenever a preset is applied or reverted",
		section = hudSection,
		position = 2
	)
	default boolean showChatNotification()
	{
		return false;
	}

	@ConfigItem(
		keyName = "enableAutoSwitch",
		name = "Enable Auto-Switch",
		description = "Automatically apply presets matched to your current Wilderness, Boss/Raid, Slayer, Bank/GE, or Clue activity",
		section = autoSection,
		position = 0
	)
	default boolean enableAutoSwitch()
	{
		return false;
	}

	@Range(min = 1, max = 15)
	@ConfigItem(
		keyName = "autoSwitchDebounceTicks",
		name = "Switch delay (ticks)",
		description = "Number of game ticks (~0.6s each) a new activity must remain active before auto-switching",
		section = autoSection,
		position = 1
	)
	default int autoSwitchDebounceTicks()
	{
		return 3;
	}

	@ConfigItem(
		keyName = "pauseAutoOnManualSwitch",
		name = "Pause auto-switch after manual pick",
		description = "Temporarily pause auto-switching whenever you manually apply a preset so it never overrides your choice",
		section = autoSection,
		position = 2
	)
	default boolean pauseAutoOnManualSwitch()
	{
		return true;
	}

	@ConfigItem(
		keyName = "cyclePresetHotkey",
		name = "Cycle next preset",
		description = "Hotkey to cycle to the next preset in your list",
		section = hotkeySection,
		position = 0
	)
	default Keybind cyclePresetHotkey()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "toggleMinimalHotkey",
		name = "Toggle Clean / Minimal",
		description = "Hotkey to toggle Clean / Minimal mode (press again to revert to your previous layout)",
		section = hotkeySection,
		position = 1
	)
	default Keybind toggleMinimalHotkey()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "revertHotkey",
		name = "Revert previous layout",
		description = "Hotkey to undo the last preset switch and restore previous plugins & overlay positions",
		section = hotkeySection,
		position = 2
	)
	default Keybind revertHotkey()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "quickPreset1Hotkey",
		name = "Quick Preset #1",
		description = "Hotkey to jump directly to the 1st preset in your list",
		section = hotkeySection,
		position = 3
	)
	default Keybind quickPreset1Hotkey()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "quickPreset2Hotkey",
		name = "Quick Preset #2",
		description = "Hotkey to jump directly to the 2nd preset in your list",
		section = hotkeySection,
		position = 4
	)
	default Keybind quickPreset2Hotkey()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "quickPreset3Hotkey",
		name = "Quick Preset #3",
		description = "Hotkey to jump directly to the 3rd preset in your list",
		section = hotkeySection,
		position = 5
	)
	default Keybind quickPreset3Hotkey()
	{
		return Keybind.NOT_SET;
	}
}
