package com.activityoverlaypresets.data;

import com.activityoverlaypresets.model.ActivityTrigger;
import com.activityoverlaypresets.model.OverlayPreset;
import com.activityoverlaypresets.model.PluginToggleState;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DefaultPresets
{
	public static final String ID_BOSSING = "bossing";
	public static final String ID_SLAYER = "slayer";
	public static final String ID_SKILLING = "skilling";
	public static final String ID_CLUES = "clues";
	public static final String ID_WILDERNESS = "wilderness";
	public static final String ID_MINIMAL = "minimal";

	private DefaultPresets()
	{
	}

	public static List<OverlayPreset> createDefaults()
	{
		List<OverlayPreset> list = new ArrayList<>();

		// Plugin keys match RuneLite's canonical configName/simpleName (lowercase), matching both core & Hub plugins.
		list.add(new OverlayPreset(
			ID_BOSSING,
			"Bossing & Raids",
			"Combat",
			"Shows combat timers, boosts, prayer, tile/NPC markers, and Combat Breakdown while hiding skilling overlays.",
			true,
			true,
			ActivityTrigger.BOSS_OR_RAID,
			rules(
				on("boostsplugin", "timersandbuffsplugin", "timersplugin", "prayerplugin",
					"tileindicatorsplugin", "npcindicatorsplugin", "specialcounterplugin",
					"combatbreakdownplugin", "bosstimersplugin", "ammoplugin", "opponentinfoplugin"),
				off("woodcuttingplugin", "miningplugin", "fishingplugin", "agilityplugin",
					"hunterplugin", "motherlodeplugin", "herbiboarplugin", "tithefarmplugin",
					"cluescrollplugin", "spotfinderplugin")
			),
			new LinkedHashMap<>()
		));

		list.add(new OverlayPreset(
			ID_SLAYER,
			"Slayer",
			"Slayer",
			"Shows Slayer, Slayer Advisor, Ground Items, Boosts, Timers, Cannon, and Ammo while hiding skilling overlays.",
			true,
			true,
			ActivityTrigger.ON_SLAYER_TASK,
			rules(
				on("slayerplugin", "slayeradvisorplugin", "grounditemsplugin", "boostsplugin",
					"timersandbuffsplugin", "timersplugin", "ammoplugin", "cannonplugin",
					"prayerplugin", "npcindicatorsplugin"),
				off("woodcuttingplugin", "miningplugin", "fishingplugin", "agilityplugin",
					"hunterplugin", "motherlodeplugin", "tithefarmplugin", "spotfinderplugin")
			),
			new LinkedHashMap<>()
		));

		list.add(new OverlayPreset(
			ID_SKILLING,
			"Skilling & AFK",
			"Skilling",
			"Enables gathering overlays, Idle Notifier, XP Tracker, and Spot Finder while clearing combat HUD clutter.",
			true,
			true,
			ActivityTrigger.SKILLING_IDLE,
			rules(
				on("woodcuttingplugin", "miningplugin", "fishingplugin", "agilityplugin",
					"hunterplugin", "idlenotifierplugin", "xptrackerplugin", "spotfinderplugin",
					"motherlodeplugin", "runecraftplugin"),
				off("combatbreakdownplugin", "specialcounterplugin", "bosstimersplugin",
					"attackstylesplugin", "npcindicatorsplugin", "slayeradvisorplugin",
					"cluescrollplugin")
			),
			new LinkedHashMap<>()
		));

		list.add(new OverlayPreset(
			ID_CLUES,
			"Clue Scrolls",
			"Clues",
			"Focuses Clue Scroll, World Map, Shortest Path, and Tile Indicators while hiding combat and skilling HUDs.",
			true,
			true,
			ActivityTrigger.HAS_CLUE_SCROLL,
			rules(
				on("cluescrollplugin", "puzzlesolverplugin", "worldmapplugin", "shortestpathplugin", "tileindicatorsplugin"),
				off("combatbreakdownplugin", "woodcuttingplugin", "miningplugin", "fishingplugin",
					"hunterplugin", "bosstimersplugin", "specialcounterplugin")
			),
			new LinkedHashMap<>()
		));

		list.add(new OverlayPreset(
			ID_WILDERNESS,
			"Wilderness / PvP",
			"Wilderness",
			"Prioritizes Player Indicators, Wilderness Lines, Timers, Boosts, and Prayer with minimal viewport clutter.",
			true,
			true,
			ActivityTrigger.WILDERNESS,
			rules(
				on("playerindicatorsplugin", "wildernesslinesplugin", "timersandbuffsplugin",
					"timersplugin", "boostsplugin", "prayerplugin", "tileindicatorsplugin"),
				off("woodcuttingplugin", "miningplugin", "fishingplugin", "agilityplugin",
					"hunterplugin", "cluescrollplugin", "spotfinderplugin", "xptrackerplugin")
			),
			new LinkedHashMap<>()
		));

		list.add(new OverlayPreset(
			ID_MINIMAL,
			"Clean / Minimal",
			"Minimal",
			"Hides noisy HUD overlays for boss focus or clean screenshots while leaving core client plugins untouched.",
			true,
			true,
			ActivityTrigger.MANUAL_ONLY,
			rules(
				on(),
				off("xptrackerplugin", "boostsplugin", "timersandbuffsplugin", "timersplugin",
					"grounditemsplugin", "npcindicatorsplugin", "tileindicatorsplugin",
					"woodcuttingplugin", "miningplugin", "fishingplugin", "agilityplugin",
					"hunterplugin", "slayerplugin", "slayeradvisorplugin", "combatbreakdownplugin",
					"tripchecklistplugin", "spotfinderplugin", "bosstimersplugin",
					"specialcounterplugin", "cluescrollplugin", "ammoplugin")
			),
			new LinkedHashMap<>()
		));

		return list;
	}

	private static String[] on(String... keys)
	{
		return keys;
	}

	private static String[] off(String... keys)
	{
		return keys;
	}

	private static Map<String, PluginToggleState> rules(String[] enableKeys, String[] disableKeys)
	{
		Map<String, PluginToggleState> map = new LinkedHashMap<>();
		for (String k : enableKeys)
		{
			map.put(k, PluginToggleState.ON);
		}
		for (String k : disableKeys)
		{
			map.put(k, PluginToggleState.OFF);
		}
		return map;
	}
}
