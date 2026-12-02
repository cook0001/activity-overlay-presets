package com.activityoverlaypresets.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;

public class PresetRollback
{
	private String previousActivePresetId;
	@Nullable
	private String appliedPresetId;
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
		this(
			previousActivePresetId,
			null,
			appliedPresetName,
			capturedAtEpochMs,
			previousPluginStates,
			overlayPositionsModified,
			previousOverlayPositions
		);
	}

	public PresetRollback(
		String previousActivePresetId,
		@Nullable String appliedPresetId,
		String appliedPresetName,
		long capturedAtEpochMs,
		Map<String, Boolean> previousPluginStates,
		boolean overlayPositionsModified,
		Map<String, String> previousOverlayPositions)
	{
		this.previousActivePresetId = previousActivePresetId;
		this.appliedPresetId = appliedPresetId;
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

	@Nullable
	public String getAppliedPresetId()
	{
		return appliedPresetId;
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
