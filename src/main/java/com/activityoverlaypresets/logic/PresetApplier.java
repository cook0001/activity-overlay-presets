package com.activityoverlaypresets.logic;

import com.activityoverlaypresets.model.OverlayPreset;
import com.activityoverlaypresets.model.PluginToggleState;
import com.activityoverlaypresets.model.PresetRollback;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginInstantiationException;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.overlay.Overlay;

@Slf4j
@Singleton
public class PresetApplier
{
	@Value
	public static class PluginInfo
	{
		String key;
		String displayName;
		String description;
		boolean enabled;
	}

	@Value
	public static class ApplyResult
	{
		int enabledCount;
		int disabledCount;
		int overlayKeysChanged;
		List<String> enabledNames;
		List<String> disabledNames;
		@Nullable
		PresetRollback rollback;

		public boolean hasAnyChanges()
		{
			return enabledCount > 0 || disabledCount > 0 || overlayKeysChanged > 0;
		}
	}

	private final PluginManager pluginManager;
	private final OverlayLayoutEngine layoutEngine;

	@Inject
	public PresetApplier(PluginManager pluginManager, OverlayLayoutEngine layoutEngine)
	{
		this.pluginManager = pluginManager;
		this.layoutEngine = layoutEngine;
	}

	public List<PluginInfo> listManageablePlugins()
	{
		List<PluginInfo> result = new ArrayList<>();
		for (Plugin plugin : pluginManager.getPlugins())
		{
			if (PluginSafetyGuard.isProtected(plugin))
			{
				continue;
			}
			String key = PluginSafetyGuard.canonicalKey(plugin);
			PluginDescriptor desc = plugin.getClass().getAnnotation(PluginDescriptor.class);
			String name = desc != null && !desc.name().isEmpty() ? desc.name() : plugin.getName();
			String description = desc != null ? desc.description() : "";
			boolean enabled = pluginManager.isPluginEnabled(plugin);
			result.add(new PluginInfo(key, name, description, enabled));
		}
		result.sort(Comparator.comparing(PluginInfo::getDisplayName, String.CASE_INSENSITIVE_ORDER));
		return result;
	}

	/**
	 * Captures currently enabled manageable plugins as ON rules into a map.
	 */
	public Map<String, PluginToggleState> captureCurrentEnabledPlugins()
	{
		Map<String, PluginToggleState> states = new LinkedHashMap<>();
		for (PluginInfo info : listManageablePlugins())
		{
			if (info.isEnabled())
			{
				states.put(info.getKey(), PluginToggleState.ON);
			}
		}
		return states;
	}

	/**
	 * Captures a complete baseline snapshot of every manageable plugin's current enabled state
	 * plus current RuneLite overlay positions so the user can always restore their original setup.
	 */
	public PresetRollback captureFullBaseline()
	{
		Map<String, Boolean> allStates = new LinkedHashMap<>();
		for (PluginInfo info : listManageablePlugins())
		{
			allStates.put(info.getKey(), info.isEnabled());
		}
		Map<String, String> layout = layoutEngine.captureCurrentLayout();
		return new PresetRollback(
			null,
			"Original Setup",
			System.currentTimeMillis(),
			allStates,
			true,
			layout
		);
	}

	/**
	 * Applies a preset's plugin toggles and optional overlay screen positions.
	 * Must be called on the Swing EDT to match RuneLite's plugin startup/shutdown threading contract.
	 */
	public ApplyResult applyPreset(
		OverlayPreset preset,
		@Nullable String previousActivePresetId,
		@Nullable Overlay ownedOverlay)
	{
		Map<String, Plugin> byKey = indexInstalledPlugins();
		Map<String, Boolean> previousStates = new LinkedHashMap<>();
		List<String> enabledNames = new ArrayList<>();
		List<String> disabledNames = new ArrayList<>();

		// Write target overlay positions before starting ON plugins so newly registered overlays
		// read the target coordinates immediately, then reload already-active overlays afterward.
		boolean shouldApplyPositions = preset.isApplyOverlayPositions() && preset.isPositionsCaptured();
		Map<String, String> previousLayout = shouldApplyPositions
			? layoutEngine.captureCurrentLayout()
			: new LinkedHashMap<>();
		int overlayChanged = shouldApplyPositions
			? layoutEngine.writeLayoutConfig(preset.getOverlayPositions())
			: 0;

		// Disable OFF plugins first to avoid conflicts when enabling ON plugins afterward
		for (Map.Entry<String, PluginToggleState> entry : preset.getPluginStates().entrySet())
		{
			if (entry.getValue() != PluginToggleState.OFF)
			{
				continue;
			}
			String key = PluginSafetyGuard.normalizeKey(entry.getKey());
			Plugin plugin = byKey.get(key);
			if (plugin == null || PluginSafetyGuard.isProtected(plugin))
			{
				continue;
			}
			if (pluginManager.isPluginEnabled(plugin))
			{
				if (setPluginStateSafe(plugin, false))
				{
					previousStates.put(key, true);
					disabledNames.add(displayNameOf(plugin));
				}
			}
		}

		for (Map.Entry<String, PluginToggleState> entry : preset.getPluginStates().entrySet())
		{
			if (entry.getValue() != PluginToggleState.ON)
			{
				continue;
			}
			String key = PluginSafetyGuard.normalizeKey(entry.getKey());
			Plugin plugin = byKey.get(key);
			if (plugin == null || PluginSafetyGuard.isProtected(plugin))
			{
				continue;
			}
			if (!pluginManager.isPluginEnabled(plugin) && !hasActiveConflict(plugin))
			{
				if (setPluginStateSafe(plugin, true))
				{
					previousStates.put(key, false);
					enabledNames.add(displayNameOf(plugin));
				}
			}
		}

		if (overlayChanged > 0)
		{
			layoutEngine.reloadActiveOverlays(ownedOverlay);
		}

		PresetRollback rollback = (!previousStates.isEmpty() || overlayChanged > 0)
			? new PresetRollback(
				previousActivePresetId,
				preset.getId(),
				preset.getName(),
				System.currentTimeMillis(),
				previousStates,
				overlayChanged > 0,
				previousLayout
			)
			: null;

		return new ApplyResult(
			enabledNames.size(),
			disabledNames.size(),
			overlayChanged,
			Collections.unmodifiableList(enabledNames),
			Collections.unmodifiableList(disabledNames),
			rollback
		);
	}

	/**
	 * Reverts a preset switch or restores the original baseline snapshot.
	 * Must be called on the Swing EDT.
	 */
	public ApplyResult revert(PresetRollback rollback, @Nullable Overlay ownedOverlay)
	{
		if (rollback == null || rollback.isEmpty())
		{
			return new ApplyResult(0, 0, 0, Collections.emptyList(), Collections.emptyList(), null);
		}
		Map<String, Plugin> byKey = indexInstalledPlugins();
		List<String> enabledNames = new ArrayList<>();
		List<String> disabledNames = new ArrayList<>();

		int overlayChanged = rollback.isOverlayPositionsModified()
			? layoutEngine.writeLayoutConfig(rollback.getPreviousOverlayPositions())
			: 0;

		for (Map.Entry<String, Boolean> entry : rollback.getPreviousPluginStates().entrySet())
		{
			if (Boolean.FALSE.equals(entry.getValue()))
			{
				Plugin plugin = byKey.get(PluginSafetyGuard.normalizeKey(entry.getKey()));
				if (plugin != null && !PluginSafetyGuard.isProtected(plugin) && pluginManager.isPluginEnabled(plugin))
				{
					if (setPluginStateSafe(plugin, false))
					{
						disabledNames.add(displayNameOf(plugin));
					}
				}
			}
		}

		for (Map.Entry<String, Boolean> entry : rollback.getPreviousPluginStates().entrySet())
		{
			if (Boolean.TRUE.equals(entry.getValue()))
			{
				Plugin plugin = byKey.get(PluginSafetyGuard.normalizeKey(entry.getKey()));
				if (plugin != null && !PluginSafetyGuard.isProtected(plugin) && !pluginManager.isPluginEnabled(plugin) && !hasActiveConflict(plugin))
				{
					if (setPluginStateSafe(plugin, true))
					{
						enabledNames.add(displayNameOf(plugin));
					}
				}
			}
		}

		if (overlayChanged > 0)
		{
			layoutEngine.reloadActiveOverlays(ownedOverlay);
		}

		return new ApplyResult(
			enabledNames.size(),
			disabledNames.size(),
			overlayChanged,
			Collections.unmodifiableList(enabledNames),
			Collections.unmodifiableList(disabledNames),
			null
		);
	}

	private static String displayNameOf(Plugin plugin)
	{
		PluginDescriptor desc = plugin.getClass().getAnnotation(PluginDescriptor.class);
		return (desc != null && !desc.name().isEmpty()) ? desc.name() : plugin.getName();
	}

	private Map<String, Plugin> indexInstalledPlugins()
	{
		Map<String, Plugin> map = new HashMap<>();
		for (Plugin plugin : pluginManager.getPlugins())
		{
			String key = PluginSafetyGuard.canonicalKey(plugin);
			if (!key.isEmpty())
			{
				map.put(key, plugin);
			}
		}
		return map;
	}

	private boolean hasActiveConflict(Plugin plugin)
	{
		List<Plugin> conflicts = pluginManager.conflictsForPlugin(plugin);
		if (conflicts == null || conflicts.isEmpty())
		{
			return false;
		}
		for (Plugin conflict : conflicts)
		{
			if (conflict != plugin && pluginManager.isPluginEnabled(conflict))
			{
				log.debug("Skipping enabling {} because conflicting plugin {} is active", plugin.getName(), conflict.getName());
				return true;
			}
		}
		return false;
	}

	private boolean setPluginStateSafe(Plugin plugin, boolean enable)
	{
		try
		{
			pluginManager.setPluginEnabled(plugin, enable);
			if (enable)
			{
				pluginManager.startPlugin(plugin);
			}
			else
			{
				pluginManager.stopPlugin(plugin);
			}
			return true;
		}
		catch (PluginInstantiationException ex)
		{
			log.warn("Failed to {} plugin {}", enable ? "start" : "stop", plugin.getName(), ex);
			pluginManager.setPluginEnabled(plugin, !enable);
			return false;
		}
	}
}
