package com.activityoverlaypresets.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class PresetRollback
{
	private String previousActivePresetId;
	private String appliedPresetName;
	private long capturedAtEpochMs;
	private Map<String, Boolean> previousPluginStates;
	private boolean overlayPositionsModified;
	private Map<String, String> previousOverlayPositions;

	public PresetRollback()
	{
		this.previousPluginStates = new LinkedHashMap<>();
		this.previousOverlayPositions = new LinkedHashMap<>();
	}

	public PresetRollback(
		String previousActivePresetId,
		String appliedPresetName,
		long capturedAtEpochMs,
		Map<String, Boolean> previousPluginStates,
		boolean overlayPositionsModified,
		Map<String, String> previousOverlayPositions)
	{
		this.previousActivePresetId = previousActivePresetId;
		this.appliedPresetName = appliedPresetName != null ? appliedPresetName : "";
		this.capturedAtEpochMs = capturedAtEpochMs;
		this.previousPluginStates = previousPluginStates != null
			? new LinkedHashMap<>(previousPluginStates)
			: new LinkedHashMap<>();
		this.overlayPositionsModified = overlayPositionsModified;
		this.previousOverlayPositions = previousOverlayPositions != null
			? new LinkedHashMap<>(previousOverlayPositions)
			: new LinkedHashMap<>();
	}

	public String getPreviousActivePresetId()
	{
		return previousActivePresetId;
	}

	public String getAppliedPresetName()
	{
		return appliedPresetName != null ? appliedPresetName : "";
	}

	public long getCapturedAtEpochMs()
	{
		return capturedAtEpochMs;
	}

	public Map<String, Boolean> getPreviousPluginStates()
	{
		return previousPluginStates != null
			? Collections.unmodifiableMap(previousPluginStates)
			: Collections.emptyMap();
	}

	public boolean isOverlayPositionsModified()
	{
		return overlayPositionsModified;
	}

	public Map<String, String> getPreviousOverlayPositions()
	{
		return previousOverlayPositions != null
			? Collections.unmodifiableMap(previousOverlayPositions)
			: Collections.emptyMap();
	}

	public boolean isEmpty()
	{
		return getPreviousPluginStates().isEmpty() && !overlayPositionsModified;
	}
}
