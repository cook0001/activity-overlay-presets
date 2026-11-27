package com.activityoverlaypresets.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.ui.overlay.OverlayManager;

@Singleton
public class OverlayLayoutEngine
{
	public static final String RUNELITE_GROUP = "runelite";
	private static final String RUNELITE_PREFIX = RUNELITE_GROUP + ".";
	private static final String SNAPCORNER_PREFIX = "snapcorner_";

	private static final String[] OVERLAY_KEY_SUFFIXES = {
		"_preferredLocation",
		"_preferredPosition",
		"_preferredSize",
		"_origin",
		"_originX",
		"_originY"
	};

	private final ConfigManager configManager;
	private final OverlayManager overlayManager;

	@Inject
	public OverlayLayoutEngine(ConfigManager configManager, OverlayManager overlayManager)
	{
		this.configManager = configManager;
		this.overlayManager = overlayManager;
	}

	/**
	 * Strictly matches only RuneLite's overlay placement and snap-corner keys inside the "runelite" config group.
	 * Unrelated RuneLite client preferences (window size, theme, notifications, etc.) are never matched.
	 */
	public static boolean isOverlayLayoutKey(String rawKey)
	{
		String key = stripGroupPrefix(rawKey);
		if (key.isEmpty())
		{
			return false;
		}
		if (key.startsWith(SNAPCORNER_PREFIX))
		{
			return true;
		}
		for (String suffix : OVERLAY_KEY_SUFFIXES)
		{
			if (key.endsWith(suffix) && key.length() > suffix.length())
			{
				return true;
			}
		}
		return false;
	}

	public static String stripGroupPrefix(String fullKey)
	{
		if (fullKey == null)
		{
			return "";
		}
		if (fullKey.startsWith(RUNELITE_PREFIX))
		{
			return fullKey.substring(RUNELITE_PREFIX.length());
		}
		return fullKey;
	}

	public Map<String, String> captureCurrentLayout()
	{
		List<String> keys = configManager.getConfigurationKeys(RUNELITE_PREFIX);
		if (keys == null || keys.isEmpty())
		{
			return new LinkedHashMap<>();
		}

		List<String> matchingSubKeys = new ArrayList<>();
		for (String fullKey : keys)
		{
			String subKey = stripGroupPrefix(fullKey);
			if (isOverlayLayoutKey(subKey))
			{
				matchingSubKeys.add(subKey);
			}
		}
		Collections.sort(matchingSubKeys);

		Map<String, String> snapshot = new LinkedHashMap<>(matchingSubKeys.size() * 2);
		for (String subKey : matchingSubKeys)
		{
			String val = configManager.getConfiguration(RUNELITE_GROUP, subKey);
			if (val != null && !val.isEmpty())
			{
				snapshot.put(subKey, val);
			}
		}
		return snapshot;
	}

	/**
	 * Writes a previously captured overlay position snapshot to ConfigManager without reloading yet.
	 * Only overlay placement and snap-corner keys are modified.
	 */
	public int writeLayoutConfig(Map<String, String> targetLayout)
	{
		Map<String, String> safeTarget = targetLayout != null ? targetLayout : Collections.emptyMap();
		Map<String, String> current = captureCurrentLayout();

		int changed = 0;
		for (String existingKey : current.keySet())
		{
			if (isOverlayLayoutKey(existingKey) && !safeTarget.containsKey(existingKey))
			{
				configManager.unsetConfiguration(RUNELITE_GROUP, existingKey);
				changed++;
			}
		}

		for (Map.Entry<String, String> entry : safeTarget.entrySet())
		{
			String key = stripGroupPrefix(entry.getKey());
			String val = entry.getValue();
			if (!isOverlayLayoutKey(key))
			{
				continue;
			}
			if (val == null || val.isEmpty())
			{
				if (current.containsKey(key))
				{
					configManager.unsetConfiguration(RUNELITE_GROUP, key);
					changed++;
				}
				continue;
			}
			if (!Objects.equals(current.get(key), val))
			{
				configManager.setConfiguration(RUNELITE_GROUP, key, val);
				changed++;
			}
		}
		return changed;
	}

	/**
	 * Immediately reloads all active RuneLite overlays and snap corners from ConfigManager
	 * without broadcasting a global ProfileChanged event.
	 */
	public void reloadActiveOverlays()
	{
		if (overlayManager != null)
		{
			overlayManager.onProfileChanged(new ProfileChanged());
		}
	}

	public int applyLayout(Map<String, String> targetLayout)
	{
		int changed = writeLayoutConfig(targetLayout);
		if (changed > 0)
		{
			reloadActiveOverlays();
		}
		return changed;
	}
}
