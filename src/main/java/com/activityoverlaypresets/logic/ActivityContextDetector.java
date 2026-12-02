package com.activityoverlaypresets.logic;

import com.activityoverlaypresets.model.ActivityTrigger;
import com.activityoverlaypresets.model.OverlayPreset;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import lombok.Builder;
import lombok.Value;

public final class ActivityContextDetector
{
	private static final Set<Integer> BOSS_REGION_IDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
		9023,  // Vorkath
		9007, 9008, // Zulrah
		11347, 11603, 11602, 11346, 11601, // God Wars Dungeon & Nex
		5536,  // Alchemical Hydra
		4883, 5140, 5395, // Cerberus
		11844, 11842, // Corporeal Beast
		13972, // Kalphite Queen
		9033,  // King Black Dragon
		9116,  // Kraken
		11851, 11850, 12363, 12362, // Abyssal Sire
		9363, 9619, // Thermonuclear Smoke Devil
		11330, // Phantom Muspah
		7512, 7768, // Gauntlet / Corrupted Gauntlet
		9551, 9043, 7216, // Fight Caves / Inferno / Fortis Colosseum
		15515, // Nightmare / Phosani
		4405, 12132, 8291, 10595, // DT2 Bosses (Vardorvis, Duke, Leviathan, Whisperer)
		11589, // Dagannoth Kings
		14231, 14131, // Barrows
		6993, 6992, // Giant Mole
		7322,  // Sarachnis
		6727,  // Grotesque Guardians
		14489, 14745, // Araxxor
		13210, // Scurrius
		5526, 5782, 5783, 6038, // Perilous Moons
		11669  // Royal Titans
	)));

	private static final Set<Integer> BANK_HUB_REGION_IDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
		12598, // Grand Exchange
		12597, // Varrock West Bank
		12853, // Varrock East Bank
		10806, // Seers' Village Bank
		12342, // Edgeville Bank
		11828, // Falador West Bank
		12084, // Falador East Bank
		9776,  // Castle Wars Bank
		11571, // Crafting Guild Bank
		4922,  // Farming Guild
		12344, 12600 // Ferox Enclave
	)));

	@Value
	@Builder
	public static class ContextSnapshot
	{
		boolean loggedIn;
		int regionId;
		boolean inInstance;
		boolean inWilderness;
		boolean inRaid;
		boolean onSlayerTask;
		boolean bankOpen;
		boolean hasClueScroll;
		boolean inCombat;

		public static ContextSnapshot loggedOut()
		{
			return ContextSnapshot.builder().loggedIn(false).build();
		}
	}

	private ActivityTrigger pendingTrigger;
	private int pendingTicks;
	private ActivityTrigger lastCommittedTrigger;

	public static Set<ActivityTrigger> evaluateTriggers(ContextSnapshot ctx)
	{
		if (ctx == null || !ctx.isLoggedIn())
		{
			return Collections.emptySet();
		}
		EnumSet<ActivityTrigger> active = EnumSet.noneOf(ActivityTrigger.class);
		if (ctx.isInWilderness())
		{
			active.add(ActivityTrigger.WILDERNESS);
		}
		if (ctx.isInRaid() || isBossRegion(ctx.getRegionId()))
		{
			active.add(ActivityTrigger.BOSS_OR_RAID);
		}
		if (ctx.isOnSlayerTask())
		{
			active.add(ActivityTrigger.ON_SLAYER_TASK);
		}
		if (ctx.isBankOpen() || isBankHubRegion(ctx.getRegionId()))
		{
			active.add(ActivityTrigger.AT_BANK_OR_GE);
		}
		if (ctx.isHasClueScroll())
		{
			active.add(ActivityTrigger.HAS_CLUE_SCROLL);
		}
		if (!ctx.isInWilderness() && !ctx.isInRaid() && !isBossRegion(ctx.getRegionId()) && !ctx.isInCombat())
		{
			active.add(ActivityTrigger.SKILLING_IDLE);
		}
		return active;
	}

	public static ActivityTrigger primaryTrigger(ContextSnapshot ctx)
	{
		Set<ActivityTrigger> active = evaluateTriggers(ctx);
		ActivityTrigger best = ActivityTrigger.MANUAL_ONLY;
		for (ActivityTrigger t : active)
		{
			if (t.getPriority() > best.getPriority())
			{
				best = t;
			}
		}
		return best;
	}

	@Nullable
	public static OverlayPreset matchHighestPriorityPreset(ContextSnapshot ctx, List<OverlayPreset> presets)
	{
		if (ctx == null || !ctx.isLoggedIn() || presets == null || presets.isEmpty())
		{
			return null;
		}
		Set<ActivityTrigger> active = evaluateTriggers(ctx);
		OverlayPreset best = null;
		int bestPriority = 0;
		for (OverlayPreset preset : presets)
		{
			ActivityTrigger trigger = preset.getAutoTrigger();
			if (trigger == ActivityTrigger.MANUAL_ONLY || !active.contains(trigger))
			{
				continue;
			}
			int prio = trigger.getPriority();
			if (prio > bestPriority || (prio == bestPriority && best != null && best.isBuiltIn() && !preset.isBuiltIn()))
			{
				best = preset;
				bestPriority = prio;
			}
		}
		return best;
	}

	/**
	 * Debounces trigger changes across ticks so brief region transitions do not cause rapid layout flickers.
	 * Returns the newly stable trigger when ready to auto-switch, or null if unchanged / debouncing.
	 */
	@Nullable
	public synchronized ActivityTrigger pollDebouncedTrigger(
		@Nullable ActivityTrigger candidateTrigger,
		int requiredDebounceTicks)
	{
		int threshold = Math.max(1, requiredDebounceTicks);
		if (candidateTrigger == null || candidateTrigger == ActivityTrigger.MANUAL_ONLY)
		{
			pendingTrigger = null;
			pendingTicks = 0;
			return null;
		}
		if (candidateTrigger == lastCommittedTrigger)
		{
			pendingTrigger = null;
			pendingTicks = 0;
			return null;
		}
		if (candidateTrigger == pendingTrigger)
		{
			pendingTicks++;
		}
		else
		{
			pendingTrigger = candidateTrigger;
			pendingTicks = 1;
		}

		if (pendingTicks >= threshold)
		{
			lastCommittedTrigger = candidateTrigger;
			pendingTrigger = null;
			pendingTicks = 0;
			return candidateTrigger;
		}
		return null;
	}

	public synchronized void resetDebounce()
	{
		pendingTrigger = null;
		pendingTicks = 0;
		lastCommittedTrigger = null;
	}

	public synchronized void markTriggerCommitted(@Nullable ActivityTrigger trigger)
	{
		this.lastCommittedTrigger = trigger;
		this.pendingTrigger = null;
		this.pendingTicks = 0;
	}

	public static boolean isBossRegion(int regionId)
	{
		return BOSS_REGION_IDS.contains(regionId);
	}

	public static boolean isBankHubRegion(int regionId)
	{
		return BANK_HUB_REGION_IDS.contains(regionId);
	}

	public static boolean isClueItemName(@Nullable String itemName)
	{
		if (itemName == null || itemName.isEmpty())
		{
			return false;
		}
		String lower = itemName.toLowerCase(Locale.ROOT);
		return lower.startsWith("clue scroll (")
			|| lower.startsWith("scroll box (")
			|| lower.startsWith("challenge scroll (")
			|| lower.equals("clue scroll");
	}
}
