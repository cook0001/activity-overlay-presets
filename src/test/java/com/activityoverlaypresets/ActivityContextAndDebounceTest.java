package com.activityoverlaypresets;

import com.activityoverlaypresets.data.DefaultPresets;
import com.activityoverlaypresets.logic.ActivityContextDetector;
import com.activityoverlaypresets.logic.ActivityContextDetector.ContextSnapshot;
import com.activityoverlaypresets.model.ActivityTrigger;
import com.activityoverlaypresets.model.OverlayPreset;
import java.util.List;
import org.junit.Test;

import static org.junit.Assert.*;

public class ActivityContextAndDebounceTest
{
	@Test
	public void prioritizesWildernessOverBossOverSlayerOverBankOverClueOverSkilling()
	{
		List<OverlayPreset> presets = DefaultPresets.createDefaults();

		// Wilderness beats Slayer + Clue + Boss
		ContextSnapshot wildy = ContextSnapshot.builder()
			.loggedIn(true)
			.regionId(12603)
			.inWilderness(true)
			.onSlayerTask(true)
			.hasClueScroll(true)
			.build();
		assertEquals(DefaultPresets.ID_WILDERNESS,
			ActivityContextDetector.matchHighestPriorityPreset(wildy, presets).getId());

		// Vorkath boss region beats Slayer task
		ContextSnapshot vorkath = ContextSnapshot.builder()
			.loggedIn(true)
			.regionId(9023)
			.onSlayerTask(true)
			.build();
		assertEquals(DefaultPresets.ID_BOSSING,
			ActivityContextDetector.matchHighestPriorityPreset(vorkath, presets).getId());

		// Active Raid beats Slayer task
		ContextSnapshot cox = ContextSnapshot.builder()
			.loggedIn(true)
			.regionId(13137)
			.inRaid(true)
			.onSlayerTask(true)
			.build();
		assertEquals(DefaultPresets.ID_BOSSING,
			ActivityContextDetector.matchHighestPriorityPreset(cox, presets).getId());

		// Active Slayer task outside boss/wildy matches Slayer
		ContextSnapshot slayer = ContextSnapshot.builder()
			.loggedIn(true)
			.regionId(6557) // Catacombs
			.onSlayerTask(true)
			.build();
		assertEquals(DefaultPresets.ID_SLAYER,
			ActivityContextDetector.matchHighestPriorityPreset(slayer, presets).getId());

		// Clue scroll in inventory when off-task matches Clues
		ContextSnapshot clue = ContextSnapshot.builder()
			.loggedIn(true)
			.regionId(12850)
			.hasClueScroll(true)
			.build();
		assertEquals(DefaultPresets.ID_CLUES,
			ActivityContextDetector.matchHighestPriorityPreset(clue, presets).getId());

		// Peaceful skilling outside combat/slayer/wildy matches Skilling
		ContextSnapshot skilling = ContextSnapshot.builder()
			.loggedIn(true)
			.regionId(10806)
			.build();
		assertEquals(DefaultPresets.ID_SKILLING,
			ActivityContextDetector.matchHighestPriorityPreset(skilling, presets).getId());
	}

	@Test
	public void debounceRequiresConsecutiveTicksBeforeSwitching()
	{
		ActivityContextDetector detector = new ActivityContextDetector();

		assertNull(detector.pollDebouncedTrigger(ActivityTrigger.WILDERNESS, 3));
		assertNull(detector.pollDebouncedTrigger(ActivityTrigger.WILDERNESS, 3));
		assertEquals(ActivityTrigger.WILDERNESS, detector.pollDebouncedTrigger(ActivityTrigger.WILDERNESS, 3));

		// Already committed -> should not re-trigger on subsequent ticks
		assertNull(detector.pollDebouncedTrigger(ActivityTrigger.WILDERNESS, 3));

		// Brief flicker to Bank/GE then back should not switch
		assertNull(detector.pollDebouncedTrigger(ActivityTrigger.AT_BANK_OR_GE, 3));
		assertNull(detector.pollDebouncedTrigger(ActivityTrigger.WILDERNESS, 3));

		// Sustained move to Boss/Raid switches on 3rd tick
		assertNull(detector.pollDebouncedTrigger(ActivityTrigger.BOSS_OR_RAID, 3));
		assertNull(detector.pollDebouncedTrigger(ActivityTrigger.BOSS_OR_RAID, 3));
		assertEquals(ActivityTrigger.BOSS_OR_RAID, detector.pollDebouncedTrigger(ActivityTrigger.BOSS_OR_RAID, 3));
	}

	@Test
	public void clueItemNameMatchingHandlesAllTiersSafely()
	{
		assertTrue(ActivityContextDetector.isClueItemName("Clue scroll (easy)"));
		assertTrue(ActivityContextDetector.isClueItemName("Clue scroll (master)"));
		assertTrue(ActivityContextDetector.isClueItemName("Scroll box (hard)"));
		assertTrue(ActivityContextDetector.isClueItemName("Challenge scroll (medium)"));
		assertFalse(ActivityContextDetector.isClueItemName("Maple logs"));
		assertFalse(ActivityContextDetector.isClueItemName(""));
		assertFalse(ActivityContextDetector.isClueItemName(null));
	}

	@Test
	public void matchesNewBossRegionsAndPrefersCustomPresetsOnPriorityTie()
	{
		assertTrue(ActivityContextDetector.isBossRegion(9007)); // Zulrah secondary chunk
		assertTrue(ActivityContextDetector.isBossRegion(5526)); // Perilous Moons
		assertTrue(ActivityContextDetector.isBossRegion(5783)); // Perilous Moons
		assertTrue(ActivityContextDetector.isBossRegion(6038)); // Perilous Moons
		assertTrue(ActivityContextDetector.isBossRegion(9619)); // Thermy secondary chunk

		List<OverlayPreset> presets = new java.util.ArrayList<>(DefaultPresets.createDefaults());
		OverlayPreset customBoss = new OverlayPreset(
			"custom-zulrah",
			"Zulrah Custom",
			"Custom",
			"Custom Zulrah layout",
			false,
			true,
			ActivityTrigger.BOSS_OR_RAID,
			java.util.Collections.emptyMap(),
			java.util.Collections.emptyMap()
		);
		presets.add(customBoss);

		ContextSnapshot zulrah = ContextSnapshot.builder()
			.loggedIn(true)
			.regionId(9007)
			.build();
		assertEquals("custom-zulrah",
			ActivityContextDetector.matchHighestPriorityPreset(zulrah, presets).getId());
	}
}
