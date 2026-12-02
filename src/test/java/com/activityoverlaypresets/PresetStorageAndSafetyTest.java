package com.activityoverlaypresets;

import com.activityoverlaypresets.data.DefaultPresets;
import com.activityoverlaypresets.logic.OverlayLayoutEngine;
import com.activityoverlaypresets.logic.PluginSafetyGuard;
import com.activityoverlaypresets.logic.PresetStorage;
import com.activityoverlaypresets.model.ActivityTrigger;
import com.activityoverlaypresets.model.OverlayPreset;
import com.activityoverlaypresets.model.PluginToggleState;
import com.activityoverlaypresets.model.PresetRollback;
import com.google.gson.Gson;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.Test;

import static org.junit.Assert.*;

public class PresetStorageAndSafetyTest
{
	@Test
	public void defaultPresetsAreValidAndNeverTargetProtectedPlugins()
	{
		List<OverlayPreset> defaults = DefaultPresets.createDefaults();
		assertEquals(6, defaults.size());

		Set<String> seenIds = new HashSet<>();
		for (OverlayPreset p : defaults)
		{
			assertTrue("Duplicate preset id: " + p.getId(), seenIds.add(p.getId()));
			assertFalse("Empty name", p.getName().trim().isEmpty());
			assertTrue("Built-in flag should be true", p.isBuiltIn());

			for (String pluginKey : p.getPluginStates().keySet())
			{
				assertFalse("Default preset " + p.getId() + " must not touch protected plugin " + pluginKey,
					PluginSafetyGuard.isProtectedKey(pluginKey));
			}
		}
	}

	@Test
	public void safetyGuardProtectsCoreAndSelfPlugins()
	{
		assertTrue(PluginSafetyGuard.isProtectedKey("activityoverlaypresetsplugin"));
		assertTrue(PluginSafetyGuard.isProtectedKey("ActivityOverlayPresetsPlugin"));
		assertTrue(PluginSafetyGuard.isProtectedKey("gpuplugin"));
		assertTrue(PluginSafetyGuard.isProtectedKey("configplugin"));
		assertTrue(PluginSafetyGuard.isProtectedKey("stretchedmodeplugin"));
		assertTrue(PluginSafetyGuard.isProtectedKey(""));
		assertTrue(PluginSafetyGuard.isProtectedKey(null));

		assertFalse(PluginSafetyGuard.isProtectedKey("slayerplugin"));
		assertFalse(PluginSafetyGuard.isProtectedKey("woodcuttingplugin"));
		assertFalse(PluginSafetyGuard.isProtectedKey("combatbreakdownplugin"));
	}

	@Test
	public void overlayLayoutEngineStrictlyFiltersRuneLiteOverlayKeys()
	{
		// Must match user overlay/widget placement suffixes and snapcorner_ keys
		assertTrue(OverlayLayoutEngine.isOverlayLayoutKey("runelite.BoostsOverlay_preferredLocation"));
		assertTrue(OverlayLayoutEngine.isOverlayLayoutKey("BoostsOverlay_preferredPosition"));
		assertTrue(OverlayLayoutEngine.isOverlayLayoutKey("SlayerHudOverlay_preferredSize"));
		assertTrue(OverlayLayoutEngine.isOverlayLayoutKey("CombatBreakdownOverlay_origin"));
		assertTrue(OverlayLayoutEngine.isOverlayLayoutKey("CombatBreakdownOverlay_originX"));
		assertTrue(OverlayLayoutEngine.isOverlayLayoutKey("CombatBreakdownOverlay_originY"));
		assertTrue(OverlayLayoutEngine.isOverlayLayoutKey("runelite.snapcorner_TOP_LEFT"));
		assertTrue(OverlayLayoutEngine.isOverlayLayoutKey("snapcorner_BOTTOM_RIGHT"));
		assertTrue(OverlayLayoutEngine.isOverlayLayoutKey("runelite.RESIZABLE_MINIMAP_STONES_WIDGET_preferredPosition"));

		// Internal CornerOverlay_* frames are excluded from normal preset captures, but included in full Reset Positions
		assertFalse(OverlayLayoutEngine.isOverlayLayoutKey("runelite.CornerOverlay_TOP_LEFT_preferredLocation"));
		assertTrue(OverlayLayoutEngine.isAnyOverlayResetKey("runelite.CornerOverlay_TOP_LEFT_preferredLocation"));

		// Must NEVER match unrelated RuneLite client preferences
		assertFalse(OverlayLayoutEngine.isOverlayLayoutKey("runelite.gameSize"));
		assertFalse(OverlayLayoutEngine.isAnyOverlayResetKey("runelite.gameSize"));
		assertFalse(OverlayLayoutEngine.isOverlayLayoutKey("runelite.overlayBackgroundColor"));
		assertFalse(OverlayLayoutEngine.isAnyOverlayResetKey("runelite.overlayBackgroundColor"));
		assertFalse(OverlayLayoutEngine.isOverlayLayoutKey("runelite.fontType"));
		assertFalse(OverlayLayoutEngine.isOverlayLayoutKey("runelite.gpuplugin"));
		assertFalse(OverlayLayoutEngine.isOverlayLayoutKey("_preferredLocation"));
		assertFalse(OverlayLayoutEngine.isOverlayLayoutKey(""));

		Map<String, String> prefixed = new LinkedHashMap<>();
		prefixed.put("runelite.BoostsOverlay_preferredLocation", "10:20");
		prefixed.put("snapcorner_TOP_LEFT", "0:0");
		prefixed.put("runelite.CornerOverlay_TOP_LEFT_preferredLocation", "5:5");
		prefixed.put("runelite.gameSize", "1280x720");
		Map<String, String> normalized = OverlayLayoutEngine.normalizeLayoutKeys(prefixed);
		assertEquals(2, normalized.size());
		assertEquals("10:20", normalized.get("BoostsOverlay_preferredLocation"));
		assertEquals("0:0", normalized.get("snapcorner_TOP_LEFT"));
		assertFalse(normalized.containsKey("runelite.BoostsOverlay_preferredLocation"));
	}

	@Test
	public void presetCopyIsolatesMutableMaps()
	{
		OverlayPreset original = DefaultPresets.createDefaults().get(0);
		OverlayPreset copy = original.copy();
		copy.setName("Modified");
		copy.setPluginState("slayerplugin", PluginToggleState.ON);
		copy.getOverlayPositions().put("TestOverlay_preferredLocation", "1:2");

		assertEquals("Bossing & Raids", original.getName());
		assertEquals(PluginToggleState.IGNORE, original.getPluginState("slayerplugin"));
		assertFalse(original.getOverlayPositions().containsKey("TestOverlay_preferredLocation"));
	}

	@Test
	public void presetAndRollbackJsonRoundTripAndMalformedRecovery()
	{
		Gson gson = new Gson();
		List<OverlayPreset> defaults = DefaultPresets.createDefaults();
		Map<String, String> pos = new LinkedHashMap<>();
		pos.put("SlayerHudOverlay_preferredLocation", "12:48");
		pos.put("snapcorner_TOP_LEFT", "0:0");
		defaults.get(0).setOverlayPositions(pos);
		defaults.get(0).setPositionsCaptured(true);
		defaults.get(1).setOverlayPositions(Collections.emptyMap());
		defaults.get(1).setPositionsCaptured(true);

		String json = PresetStorage.serializePresets(gson, defaults);
		List<OverlayPreset> restored = PresetStorage.deserializePresets(gson, json);
		assertEquals(defaults.size(), restored.size());
		assertEquals(DefaultPresets.ID_BOSSING, restored.get(0).getId());
		assertEquals("12:48", restored.get(0).getOverlayPositions().get("SlayerHudOverlay_preferredLocation"));
		assertTrue(restored.get(0).isPositionsCaptured());
		assertTrue("Explicitly captured default layout (0 keys) must round-trip", restored.get(1).isPositionsCaptured());
		assertFalse("Uncaptured starter preset must stay false", restored.get(2).isPositionsCaptured());
		assertEquals(ActivityTrigger.BOSS_OR_RAID, restored.get(0).getAutoTrigger());
		assertEquals(PluginToggleState.ON, restored.get(0).getPluginState("boostsplugin"));
		assertEquals(PluginToggleState.IGNORE, restored.get(0).getPluginState("nonexistentplugin"));

		assertTrue(PresetStorage.deserializePresets(gson, "{broken").isEmpty());
		assertTrue(PresetStorage.deserializePresets(gson, null).isEmpty());

		PresetRollback rb = new PresetRollback(
			DefaultPresets.ID_SKILLING,
			"Bossing & Raids",
			1_700_000_000_000L,
			Collections.singletonMap("woodcuttingplugin", true),
			true,
			pos
		);
		String rbJson = PresetStorage.serializeRollback(gson, rb);
		PresetRollback restoredRb = PresetStorage.deserializeRollback(gson, rbJson);
		assertNotNull(restoredRb);
		assertEquals(DefaultPresets.ID_SKILLING, restoredRb.getPreviousActivePresetId());
		assertEquals(Boolean.TRUE, restoredRb.getPreviousPluginStates().get("woodcuttingplugin"));
		assertTrue(restoredRb.isOverlayPositionsModified());
		assertNull(PresetStorage.deserializeRollback(gson, "{bad"));

		java.util.Deque<PresetRollback> stack = new java.util.ArrayDeque<>();
		stack.push(rb);
		stack.push(new PresetRollback(DefaultPresets.ID_BOSSING, "Minimal", 1_700_000_001_000L,
			Collections.singletonMap("slayerplugin", true), false, Collections.emptyMap()));
		String stackJson = PresetStorage.serializeRollbackStack(gson, stack);
		java.util.Deque<PresetRollback> restoredStack = PresetStorage.deserializeRollbackStack(gson, stackJson);
		assertEquals(2, restoredStack.size());
		assertEquals("Minimal", restoredStack.pop().getAppliedPresetName());
		assertEquals("Bossing & Raids", restoredStack.pop().getAppliedPresetName());
	}

	@Test
	public void iconsAreValidRgbaPngsWithinHubLimits() throws Exception
	{
		BufferedImage root = ImageIO.read(new File("icon.png"));
		assertNotNull("Missing root icon.png", root);
		assertEquals(48, root.getWidth());
		assertEquals(48, root.getHeight());
		assertTrue(root.getColorModel().hasAlpha());

		BufferedImage nav = ImageIO.read(getClass().getResourceAsStream("/com/activityoverlaypresets/icon.png"));
		assertNotNull("Missing sidebar icon resource", nav);
		assertEquals(16, nav.getWidth());
		assertEquals(16, nav.getHeight());
		assertTrue(nav.getColorModel().hasAlpha());
	}
}
