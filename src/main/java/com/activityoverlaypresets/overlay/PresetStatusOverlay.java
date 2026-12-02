package com.activityoverlaypresets.overlay;

import com.activityoverlaypresets.ActivityOverlayPresetsConfig;
import com.activityoverlaypresets.ActivityOverlayPresetsConfig.HudVisibility;
import com.activityoverlaypresets.ActivityOverlayPresetsPlugin;
import com.activityoverlaypresets.model.OverlayPreset;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import javax.inject.Inject;
import net.runelite.api.MenuAction;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayMenuEntry;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;

public class PresetStatusOverlay extends OverlayPanel
{
	public static final String MENU_SWITCH_PREFIX = "Switch: ";
	public static final String MENU_REVERT = "Undo Last Switch";
	public static final String MENU_RESTORE_ORIGINAL = "Restore Original Setup";
	public static final String MENU_RESET_POSITIONS = "Reset Overlay Positions";
	public static final String MENU_TOGGLE_AUTO = "Toggle Auto-Switch";

	private static final Color GOLD = new Color(240, 198, 92);
	private static final Color GOOD = new Color(96, 212, 134);
	private static final Color AMBER = new Color(238, 174, 72);
	private static final Color MUTED = new Color(185, 185, 185);
	private static final int MIN_WIDTH = 128;
	private static final int HORIZONTAL_PADDING = 22;
	private static final int MAX_MENU_PRESETS = 16;

	private final ActivityOverlayPresetsPlugin plugin;
	private final ActivityOverlayPresetsConfig config;
	private volatile Map<String, String> menuOptionToPresetId = Collections.emptyMap();

	@Inject
	public PresetStatusOverlay(
		ActivityOverlayPresetsPlugin plugin,
		ActivityOverlayPresetsConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;

		setPosition(OverlayPosition.TOP_LEFT);
		setPriority(Overlay.PRIORITY_LOW);
		setLayer(OverlayLayer.ABOVE_WIDGETS);

		rebuildMenuEntries(null);
	}

	public void rebuildMenuEntries(@Nullable List<OverlayPreset> presets)
	{
		Map<String, String> nextMap = new LinkedHashMap<>();
		getMenuEntries().clear();
		getMenuEntries().add(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OverlayManager.OPTION_CONFIGURE, "Overlay Presets"));
		if (presets != null)
		{
			int limit = Math.min(MAX_MENU_PRESETS, presets.size());
			for (int i = 0; i < limit; i++)
			{
				OverlayPreset p = presets.get(i);
				String baseOption = MENU_SWITCH_PREFIX + p.getName();
				String option = baseOption;
				if (nextMap.containsKey(option))
				{
					int suffix = 2;
					while (nextMap.containsKey(baseOption + " (" + suffix + ")"))
					{
						suffix++;
					}
					option = baseOption + " (" + suffix + ")";
				}
				nextMap.put(option, p.getId());
				getMenuEntries().add(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY, option, "Overlay Presets"));
			}
		}
		menuOptionToPresetId = Collections.unmodifiableMap(nextMap);
		getMenuEntries().add(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY, MENU_REVERT, "Overlay Presets"));
		getMenuEntries().add(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY, MENU_RESTORE_ORIGINAL, "Overlay Presets"));
		getMenuEntries().add(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY, MENU_RESET_POSITIONS, "Overlay Presets"));
		getMenuEntries().add(new OverlayMenuEntry(MenuAction.RUNELITE_OVERLAY, MENU_TOGGLE_AUTO, "Overlay Presets"));
	}

	@Nullable
	public String getPresetIdForMenuOption(@Nullable String option)
	{
		return option != null ? menuOptionToPresetId.get(option) : null;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		HudVisibility visibility = config.hudVisibility();
		if (visibility == HudVisibility.HIDDEN)
		{
			return null;
		}

		OverlayPreset active = plugin.getActivePreset();
		if (visibility == HudVisibility.ACTIVE_ONLY && active == null)
		{
			return null;
		}

		FontMetrics fm = graphics.getFontMetrics();
		int maxWidth = MIN_WIDTH;

		String activeName = active != null ? active.getName() : "None";
		maxWidth = addRow(fm, maxWidth, "Preset", activeName, Color.WHITE, active != null ? GOLD : MUTED);

		if (config.showAutoStatusOnHud() && config.enableAutoSwitch())
		{
			boolean paused = plugin.isAutoSwitchPaused();
			maxWidth = addRow(fm, maxWidth, "Auto", paused ? "Paused" : "On", MUTED, paused ? AMBER : GOOD);
		}

		panelComponent.setPreferredSize(new Dimension(maxWidth, 0));
		return super.render(graphics);
	}

	private int addRow(
		FontMetrics fm,
		int currentMax,
		String left,
		String right,
		Color leftColor,
		Color rightColor)
	{
		panelComponent.getChildren().add(LineComponent.builder()
			.left(left)
			.leftColor(leftColor)
			.right(right)
			.rightColor(rightColor)
			.build());
		int width = fm.stringWidth(left) + fm.stringWidth(right) + HORIZONTAL_PADDING + 12;
		return Math.max(currentMax, width);
	}
}
