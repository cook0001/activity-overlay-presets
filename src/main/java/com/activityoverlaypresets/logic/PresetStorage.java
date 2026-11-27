package com.activityoverlaypresets.logic;

import com.activityoverlaypresets.data.DefaultPresets;
import com.activityoverlaypresets.model.OverlayPreset;
import com.activityoverlaypresets.model.PresetRollback;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;

@Slf4j
@Singleton
public class PresetStorage
{
	public static final String CONFIG_GROUP = "activityoverlaypresets";
	private static final String KEY_PRESETS = "presets_v1";
	private static final String KEY_ACTIVE_PRESET_ID = "active_preset_id";
	private static final String KEY_ROLLBACK = "rollback_v1";
	private static final String KEY_AUTO_PAUSED = "auto_switch_paused";
	private static final String KEY_SELECTED_TAB = "ui_selected_tab";

	private final ConfigManager configManager;
	private final Gson gson;

	@Inject
	public PresetStorage(ConfigManager configManager, Gson gson)
	{
		this.configManager = configManager;
		this.gson = gson;
	}

	public List<OverlayPreset> loadPresets()
	{
		String raw = configManager.getConfiguration(CONFIG_GROUP, KEY_PRESETS);
		List<OverlayPreset> parsed = deserializePresets(gson, raw);
		if (parsed.isEmpty())
		{
			return DefaultPresets.createDefaults();
		}
		return parsed;
	}

	public void savePresets(List<OverlayPreset> presets)
	{
		if (presets == null || presets.isEmpty())
		{
			configManager.unsetConfiguration(CONFIG_GROUP, KEY_PRESETS);
			return;
		}
		configManager.setConfiguration(CONFIG_GROUP, KEY_PRESETS, serializePresets(gson, presets));
	}

	@Nullable
	public String loadActivePresetId()
	{
		String id = configManager.getConfiguration(CONFIG_GROUP, KEY_ACTIVE_PRESET_ID);
		return (id != null && !id.trim().isEmpty()) ? id.trim() : null;
	}

	public void saveActivePresetId(@Nullable String presetId)
	{
		if (presetId == null || presetId.trim().isEmpty())
		{
			configManager.unsetConfiguration(CONFIG_GROUP, KEY_ACTIVE_PRESET_ID);
		}
		else
		{
			configManager.setConfiguration(CONFIG_GROUP, KEY_ACTIVE_PRESET_ID, presetId.trim());
		}
	}

	@Nullable
	public PresetRollback loadRollback()
	{
		String raw = configManager.getConfiguration(CONFIG_GROUP, KEY_ROLLBACK);
		return deserializeRollback(gson, raw);
	}

	public void saveRollback(@Nullable PresetRollback rollback)
	{
		if (rollback == null || rollback.isEmpty())
		{
			configManager.unsetConfiguration(CONFIG_GROUP, KEY_ROLLBACK);
		}
		else
		{
			configManager.setConfiguration(CONFIG_GROUP, KEY_ROLLBACK, serializeRollback(gson, rollback));
		}
	}

	public boolean loadAutoSwitchPaused()
	{
		return "true".equalsIgnoreCase(configManager.getConfiguration(CONFIG_GROUP, KEY_AUTO_PAUSED));
	}

	public void saveAutoSwitchPaused(boolean paused)
	{
		configManager.setConfiguration(CONFIG_GROUP, KEY_AUTO_PAUSED, Boolean.toString(paused));
	}

	public int loadSelectedTab()
	{
		String raw = configManager.getConfiguration(CONFIG_GROUP, KEY_SELECTED_TAB);
		if (raw == null || raw.trim().isEmpty())
		{
			return 0;
		}
		try
		{
			int idx = Integer.parseInt(raw.trim());
			return idx >= 0 && idx <= 2 ? idx : 0;
		}
		catch (NumberFormatException ex)
		{
			return 0;
		}
	}

	public void saveSelectedTab(int tabIndex)
	{
		configManager.setConfiguration(CONFIG_GROUP, KEY_SELECTED_TAB, Integer.toString(tabIndex));
	}

	public static String serializePresets(Gson gson, List<OverlayPreset> presets)
	{
		if (presets == null || presets.isEmpty())
		{
			return "[]";
		}
		return gson.toJson(presets.toArray(new OverlayPreset[0]));
	}

	public static List<OverlayPreset> deserializePresets(Gson gson, @Nullable String json)
	{
		List<OverlayPreset> out = new ArrayList<>();
		if (json == null || json.trim().isEmpty())
		{
			return out;
		}
		try
		{
			OverlayPreset[] arr = gson.fromJson(json, OverlayPreset[].class);
			if (arr == null)
			{
				return out;
			}
			for (OverlayPreset p : arr)
			{
				if (p != null && p.getId() != null && !p.getId().trim().isEmpty())
				{
					out.add(p);
				}
			}
		}
		catch (JsonSyntaxException ex)
		{
			log.warn("Ignoring malformed Activity Overlay Presets JSON", ex);
		}
		return out;
	}

	public static String serializeRollback(Gson gson, PresetRollback rollback)
	{
		return gson.toJson(rollback);
	}

	@Nullable
	public static PresetRollback deserializeRollback(Gson gson, @Nullable String json)
	{
		if (json == null || json.trim().isEmpty())
		{
			return null;
		}
		try
		{
			PresetRollback rb = gson.fromJson(json, PresetRollback.class);
			return (rb != null && !rb.isEmpty()) ? rb : null;
		}
		catch (JsonSyntaxException ex)
		{
			log.warn("Ignoring malformed preset rollback JSON", ex);
			return null;
		}
	}
}
