package com.activityoverlaypresets.logic;

import com.activityoverlaypresets.ActivityOverlayPresetsPlugin;
import com.google.common.base.Strings;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

public final class PluginSafetyGuard
{
	/**
	 * Core client, rendering, account, and input plugins that presets must never disable
	 * so switching overlay layouts cannot break rendering, login, config UI, or this plugin itself.
	 */
	private static final Set<String> PROTECTED_PLUGIN_KEYS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
		"activityoverlaypresetsplugin",
		"accountplugin",
		"jagexauthplugin",
		"configplugin",
		"gpuplugin",
		"hdplugin",
		"117hdplugin",
		"stretchedmodeplugin",
		"loginscreenplugin",
		"infoplugin",
		"interfacestylesplugin",
		"menuentryswapperplugin",
		"bankplugin",
		"chathistoryplugin",
		"worldhopperplugin",
		"screenshotplugin",
		"searchableplugin",
		"devtoolsplugin"
	)));

	private PluginSafetyGuard()
	{
	}

	/**
	 * Returns RuneLite's canonical lowercase plugin config key matching PluginManager.setPluginEnabled.
	 */
	public static String canonicalKey(Plugin plugin)
	{
		if (plugin == null)
		{
			return "";
		}
		PluginDescriptor desc = plugin.getClass().getAnnotation(PluginDescriptor.class);
		String raw = (desc != null && !Strings.isNullOrEmpty(desc.configName()))
			? desc.configName()
			: plugin.getClass().getSimpleName();
		return normalizeKey(raw);
	}

	public static String normalizeKey(String key)
	{
		return key != null ? key.trim().toLowerCase(Locale.ROOT) : "";
	}

	public static boolean isProtected(Plugin plugin)
	{
		if (plugin == null)
		{
			return true;
		}
		if (plugin instanceof ActivityOverlayPresetsPlugin)
		{
			return true;
		}
		PluginDescriptor desc = plugin.getClass().getAnnotation(PluginDescriptor.class);
		if (desc != null && (desc.hidden() || desc.developerPlugin()))
		{
			return true;
		}
		return isProtectedKey(canonicalKey(plugin));
	}

	public static boolean isProtectedKey(String pluginKey)
	{
		String norm = normalizeKey(pluginKey);
		return norm.isEmpty() || PROTECTED_PLUGIN_KEYS.contains(norm);
	}
}
