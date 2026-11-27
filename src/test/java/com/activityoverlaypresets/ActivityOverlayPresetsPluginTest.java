package com.activityoverlaypresets;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class ActivityOverlayPresetsPluginTest
{
	@SuppressWarnings("unchecked")
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(ActivityOverlayPresetsPlugin.class);
		RuneLite.main(args);
	}
}
