package com.activityoverlaypresets.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;

@Singleton
public class OverlayLayoutEngine
{
	@Value
	public static class ResetResult
	{
		int removedCount;
		int snapCornerCount;
	}

	public static final String RUNELITE_GROUP = "runelite";
	private static final String RUNELITE_PREFIX = RUNELITE_GROUP + ".";
	private static final String SNAPCORNER_PREFIX = "snapcorner_";
	private static final String CORNER_OVERLAY_PREFIX = "CornerOverlay_";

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
	 * Matches user-movable overlay and widget placement keys inside the "runelite" config group,
	 * excluding RuneLite's auto-generated internal CornerOverlay_* frame keys so normal preset
	 * snapshots stay clean.
	 */
	public static boolean isOverlayLayoutKey(String rawKey)
	{
		String key = stripGroupPrefix(rawKey);
		if (key.isEmpty() || key.startsWith(CORNER_OVERLAY_PREFIX))
		{
			return false;
		}
		if (key.startsWith(SNAPCORNER_PREFIX))
		{
			return true;
		}
		return hasOverlaySuffix(key);
	}

	/**
	 * Matches ALL RuneLite overlay, widget, snapcorner, and CornerOverlay placement keys for a full
	 * factory-position reset. Never matches unrelated RuneLite settings (gameSize, fonts, plugins, etc.).
	 */
	public static boolean isAnyOverlayResetKey(String rawKey)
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
		return hasOverlaySuffix(key);
	}

	private static boolean hasOverlaySuffix(String key)
	{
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

	public static Map<String, String> normalizeLayoutKeys(@Nullable Map<String, String> raw)
	{
		if (raw == null || raw.isEmpty())
		{
			return Collections.emptyMap();
		}
		Map<String, String> normalized = new LinkedHashMap<>();
		for (Map.Entry<String, String> entry : raw.entrySet())
		{
			String key = stripGroupPrefix(entry.getKey());
			if (!isOverlayLayoutKey(key))
			{
				continue;
			}
			normalized.put(key, entry.getValue());
		}
		return normalized;
	}

	/**
	 * Writes a previously captured overlay position snapshot to ConfigManager without reloading yet.
	 */
	public int writeLayoutConfig(Map<String, String> targetLayout)
	{
		Map<String, String> normalizedTarget = normalizeLayoutKeys(targetLayout);
		Map<String, String> current = captureCurrentLayout();

		int changed = 0;
		for (String existingKey : current.keySet())
		{
			if (isOverlayLayoutKey(existingKey) && !normalizedTarget.containsKey(existingKey))
			{
				configManager.unsetConfiguration(RUNELITE_GROUP, existingKey);
				changed++;
			}
		}

		for (Map.Entry<String, String> entry : normalizedTarget.entrySet())
		{
			String key = entry.getKey();
			String val = entry.getValue();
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
	 * Clears every custom RuneLite overlay, widget, and snap-corner position key so the entire HUD
	 * (including accidentally Alt+Dragged Minimap, XP Tracker, or plugin panels) snaps back to stock defaults.
	 */
	public int resetAllOverlayPositions(@Nullable Overlay ownedOverlay)
	{
		return resetAllOverlayPositionsDetailed(ownedOverlay).getRemovedCount();
	}

	public ResetResult resetAllOverlayPositionsDetailed(@Nullable Overlay ownedOverlay)
	{
		List<String> keys = configManager.getConfigurationKeys(RUNELITE_PREFIX);
		if (keys == null || keys.isEmpty())
		{
			return new ResetResult(0, 0);
		}
		int removed = 0;
		int snapCorners = 0;
		for (String fullKey : keys)
		{
			String subKey = stripGroupPrefix(fullKey);
			if (isAnyOverlayResetKey(subKey))
			{
				configManager.unsetConfiguration(RUNELITE_GROUP, subKey);
				removed++;
				if (subKey.startsWith(SNAPCORNER_PREFIX))
				{
					snapCorners++;
				}
			}
		}
		if (removed > 0)
		{
			reloadActiveOverlays(ownedOverlay);
		}
		return new ResetResult(removed, snapCorners);
	}

	/**
	 * Reloads active RuneLite overlays from ConfigManager by firing ProfileChanged.
	 */
	public void reloadActiveOverlays(@Nullable Overlay ownedOverlay)
	{
		if (overlayManager == null)
		{
			return;
		}
		overlayManager.onProfileChanged(new ProfileChanged());
	}

	public int applyLayout(Map<String, String> targetLayout, @Nullable Overlay ownedOverlay)
	{
		int changed = writeLayoutConfig(targetLayout);
		if (changed > 0)
		{
			reloadActiveOverlays(ownedOverlay);
		}
		return changed;
	}
}
