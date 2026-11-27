package com.activityoverlaypresets.model;

public enum PluginToggleState
{
	ON("On"),
	OFF("Off"),
	IGNORE("Ignore");

	private final String label;

	PluginToggleState(String label)
	{
		this.label = label;
	}

	public String getLabel()
	{
		return label;
	}

	public PluginToggleState next()
	{
		switch (this)
		{
			case ON:
				return OFF;
			case OFF:
				return IGNORE;
			case IGNORE:
			default:
				return ON;
		}
	}
}
