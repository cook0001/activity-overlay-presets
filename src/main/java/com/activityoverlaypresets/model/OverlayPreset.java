package com.activityoverlaypresets.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class OverlayPreset
{
	private String id;
	private String name;
	private String category;
	private String description;
	private boolean builtIn;
	private boolean applyOverlayPositions;
	private boolean positionsCaptured;
	private ActivityTrigger autoTrigger;
	private Map<String, PluginToggleState> pluginStates;
	private Map<String, String> overlayPositions;

	public OverlayPreset()
	{
		this.autoTrigger = ActivityTrigger.MANUAL_ONLY;
		this.pluginStates = new LinkedHashMap<>();
		this.overlayPositions = new LinkedHashMap<>();
	}

	public OverlayPreset(
		String id,
		String name,
		String category,
		String description,
		boolean builtIn,
		boolean applyOverlayPositions,
		ActivityTrigger autoTrigger,
		Map<String, PluginToggleState> pluginStates,
		Map<String, String> overlayPositions)
	{
		this.id = id;
		this.name = name != null ? name : "Unnamed Preset";
		this.category = category != null ? category : "Custom";
		this.description = description != null ? description : "";
		this.builtIn = builtIn;
		this.applyOverlayPositions = applyOverlayPositions;
		this.overlayPositions = overlayPositions != null ? new LinkedHashMap<>(overlayPositions) : new LinkedHashMap<>();
		this.positionsCaptured = !this.overlayPositions.isEmpty();
		this.autoTrigger = autoTrigger != null ? autoTrigger : ActivityTrigger.MANUAL_ONLY;
		this.pluginStates = pluginStates != null ? new LinkedHashMap<>(pluginStates) : new LinkedHashMap<>();
	}

	public OverlayPreset copyWith(String newId, String newName, boolean newBuiltIn)
	{
		OverlayPreset copy = new OverlayPreset(
			newId,
			newName,
			this.category,
			this.description,
			newBuiltIn,
			this.applyOverlayPositions,
			this.autoTrigger,
			this.pluginStates,
			this.overlayPositions
		);
		copy.setPositionsCaptured(this.positionsCaptured);
		return copy;
	}

	public OverlayPreset copy()
	{
		return copyWith(this.id, this.name, this.builtIn);
	}

	public String getId()
	{
		return id;
	}

	public String getName()
	{
		return name != null ? name : "Unnamed Preset";
	}

	public void setName(String name)
	{
		if (name != null && !name.trim().isEmpty())
		{
			this.name = name.trim();
		}
	}

	public String getCategory()
	{
		return category != null ? category : "Custom";
	}

	public void setCategory(String category)
	{
		this.category = category != null ? category : "Custom";
	}

	public String getDescription()
	{
		return description != null ? description : "";
	}

	public void setDescription(String description)
	{
		this.description = description != null ? description : "";
	}

	public boolean isBuiltIn()
	{
		return builtIn;
	}

	public boolean isApplyOverlayPositions()
	{
		return applyOverlayPositions;
	}

	public void setApplyOverlayPositions(boolean applyOverlayPositions)
	{
		this.applyOverlayPositions = applyOverlayPositions;
	}

	public ActivityTrigger getAutoTrigger()
	{
		return autoTrigger != null ? autoTrigger : ActivityTrigger.MANUAL_ONLY;
	}

	public void setAutoTrigger(ActivityTrigger autoTrigger)
	{
		this.autoTrigger = autoTrigger != null ? autoTrigger : ActivityTrigger.MANUAL_ONLY;
	}

	public Map<String, PluginToggleState> getPluginStates()
	{
		if (pluginStates == null)
		{
			pluginStates = new LinkedHashMap<>();
		}
		return pluginStates;
	}

	public PluginToggleState getPluginState(String pluginKey)
	{
		if (pluginKey == null || pluginStates == null)
		{
			return PluginToggleState.IGNORE;
		}
		PluginToggleState state = pluginStates.get(pluginKey);
		return state != null ? state : PluginToggleState.IGNORE;
	}

	public void setPluginState(String pluginKey, PluginToggleState state)
	{
		if (pluginKey == null || pluginKey.isEmpty())
		{
			return;
		}
		if (pluginStates == null)
		{
			pluginStates = new LinkedHashMap<>();
		}
		if (state == null || state == PluginToggleState.IGNORE)
		{
			pluginStates.remove(pluginKey);
		}
		else
		{
			pluginStates.put(pluginKey, state);
		}
	}

	public Map<String, String> getOverlayPositions()
	{
		if (overlayPositions == null)
		{
			overlayPositions = new LinkedHashMap<>();
		}
		return overlayPositions;
	}

	public void setOverlayPositions(Map<String, String> snapshot)
	{
		this.overlayPositions = snapshot != null ? new LinkedHashMap<>(snapshot) : new LinkedHashMap<>();
	}

	public boolean isPositionsCaptured()
	{
		return positionsCaptured || (overlayPositions != null && !overlayPositions.isEmpty());
	}

	public void setPositionsCaptured(boolean positionsCaptured)
	{
		this.positionsCaptured = positionsCaptured;
	}

	public boolean hasSavedOverlayPositions()
	{
		return overlayPositions != null && !overlayPositions.isEmpty();
	}

	public int countEnabledRules()
	{
		int count = 0;
		for (PluginToggleState s : getPluginStates().values())
		{
			if (s == PluginToggleState.ON)
			{
				count++;
			}
		}
		return count;
	}

	public int countDisabledRules()
	{
		int count = 0;
		for (PluginToggleState s : getPluginStates().values())
		{
			if (s == PluginToggleState.OFF)
			{
				count++;
			}
		}
		return count;
	}

	public Map<String, PluginToggleState> getPluginStatesView()
	{
		return Collections.unmodifiableMap(getPluginStates());
	}

	@Override
	public String toString()
	{
		return getName();
	}
}
