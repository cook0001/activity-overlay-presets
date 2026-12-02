package com.activityoverlaypresets;

import com.activityoverlaypresets.data.DefaultPresets;
import com.activityoverlaypresets.logic.ActivityContextDetector;
import com.activityoverlaypresets.logic.ActivityContextDetector.ContextSnapshot;
import com.activityoverlaypresets.logic.OverlayLayoutEngine;
import com.activityoverlaypresets.logic.PluginSafetyGuard;
import com.activityoverlaypresets.logic.PresetApplier;
import com.activityoverlaypresets.logic.PresetApplier.ApplyResult;
import com.activityoverlaypresets.logic.PresetApplier.PluginInfo;
import com.activityoverlaypresets.logic.PresetStorage;
import com.activityoverlaypresets.model.ActivityTrigger;
import com.activityoverlaypresets.model.OverlayPreset;
import com.activityoverlaypresets.model.PluginToggleState;
import com.activityoverlaypresets.model.PresetRollback;
import com.activityoverlaypresets.overlay.PresetStatusOverlay;
import com.activityoverlaypresets.ui.ActivityOverlayPresetsPanel;
import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatColorType;
import net.runelite.client.chat.ChatMessageBuilder;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.OverlayMenuClicked;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.HotkeyListener;
import net.runelite.client.util.ImageUtil;

@Slf4j
@PluginDescriptor(
	name = "Activity Overlay Presets",
	description = "Switch HUD overlay screen layouts and plugin sets per OSRS activity (Bossing, Slayer, Skilling, Clues, Wilderness, Minimal) with 1-click Revert, hotkeys, and optional auto-switching",
	tags = {"overlay", "presets", "layout", "hud", "plugins", "bossing", "slayer", "skilling", "wilderness", "clues", "minimal", "hotkey"}
)
public class ActivityOverlayPresetsPlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ConfigManager configManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private KeyManager keyManager;

	@Inject
	private ItemManager itemManager;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private ActivityOverlayPresetsConfig config;

	@Inject
	private PresetStorage storage;

	@Inject
	private OverlayLayoutEngine layoutEngine;

	@Inject
	private PresetApplier presetApplier;

	@Inject
	private PresetStatusOverlay statusOverlay;

	private static final Set<String> INTERNAL_CONFIG_KEYS = new HashSet<>(Arrays.asList(
		"presets_v1",
		"active_preset_id",
		"rollback_stack_v1",
		"rollback_v1",
		"original_baseline_v1",
		"auto_switch_paused",
		"ui_selected_tab"
	));

	private volatile ActivityOverlayPresetsPanel panel;
	private volatile NavigationButton navButton;
	private volatile boolean running;

	private final List<OverlayPreset> presets = new ArrayList<>();
	private final Deque<PresetRollback> rollbackStack = new ArrayDeque<>();
	private final ActivityContextDetector contextDetector = new ActivityContextDetector();
	private final List<HotkeyListener> hotkeyListeners = new ArrayList<>();

	@Getter
	@Nullable
	private volatile String activePresetId;

	@Nullable
	private volatile PresetRollback originalBaseline;

	@Getter
	private volatile boolean autoSwitchPaused;

	@Getter
	private volatile ContextSnapshot liveContext = ContextSnapshot.loggedOut();

	@Getter
	private volatile String lastActionSummary = "Ready - pick a preset or Save Pos";

	@Getter
	private volatile String lastActionTooltip = "Apply a preset to toggle overlays, or use Reset Pos to restore stock RuneLite UI positions.";

	private boolean cachedHasClueScroll;
	private boolean clueCheckDirty = true;
	private boolean applyingBatch;
	private int contextTickCounter;

	@Provides
	ActivityOverlayPresetsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ActivityOverlayPresetsConfig.class);
	}

	@Override
	protected void startUp()
	{
		running = true;
		synchronized (presets)
		{
			presets.clear();
			presets.addAll(storage.loadPresets());
		}

		activePresetId = storage.loadActivePresetId();
		if (activePresetId != null && findPresetById(activePresetId) == null)
		{
			activePresetId = null;
		}
		synchronized (rollbackStack)
		{
			rollbackStack.clear();
			rollbackStack.addAll(storage.loadRollbackStack());
		}
		originalBaseline = storage.loadOriginalBaseline();
		autoSwitchPaused = storage.loadAutoSwitchPaused();
		contextDetector.resetDebounce();
		clueCheckDirty = true;

		statusOverlay.rebuildMenuEntries(getPresetsSnapshot());
		overlayManager.add(statusOverlay);

		ActivityOverlayPresetsPanel createdPanel = createPanelOnEdt();
		panel = createdPanel;
		BufferedImage icon = ImageUtil.loadImageResource(ActivityOverlayPresetsPlugin.class, "/com/activityoverlaypresets/icon.png");
		navButton = NavigationButton.builder()
			.tooltip("Activity Overlay Presets")
			.icon(icon)
			.priority(7)
			.panel(createdPanel)
			.build();
		clientToolbar.addNavigation(navButton);

		registerHotkeys();
		clientThread.invokeLater(() ->
		{
			if (running)
			{
				refreshContextNow();
			}
		});
	}

	private ActivityOverlayPresetsPanel createPanelOnEdt()
	{
		if (SwingUtilities.isEventDispatchThread())
		{
			return new ActivityOverlayPresetsPanel(this, config, storage);
		}
		CompletableFuture<ActivityOverlayPresetsPanel> future = new CompletableFuture<>();
		SwingUtilities.invokeLater(() ->
		{
			try
			{
				future.complete(new ActivityOverlayPresetsPanel(this, config, storage));
			}
			catch (Throwable ex)
			{
				future.completeExceptionally(ex);
			}
		});
		try
		{
			return future.get();
		}
		catch (InterruptedException ex)
		{
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while initializing Activity Overlay Presets panel", ex);
		}
		catch (ExecutionException ex)
		{
			Throwable cause = ex.getCause();
			if (cause instanceof RuntimeException)
			{
				throw (RuntimeException) cause;
			}
			throw new IllegalStateException("Failed to initialize Activity Overlay Presets panel", cause);
		}
	}

	@Override
	protected void shutDown()
	{
		running = false;
		unregisterHotkeys();
		overlayManager.remove(statusOverlay);

		NavigationButton nav = navButton;
		navButton = null;
		if (nav != null)
		{
			clientToolbar.removeNavigation(nav);
		}
		ActivityOverlayPresetsPanel p = panel;
		panel = null;
		if (p != null)
		{
			if (SwingUtilities.isEventDispatchThread())
			{
				p.dispose();
			}
			else
			{
				SwingUtilities.invokeLater(p::dispose);
			}
		}

		contextDetector.resetDebounce();
		liveContext = ContextSnapshot.loggedOut();
		cachedHasClueScroll = false;
		clueCheckDirty = true;
	}

	private void registerHotkeys()
	{
		unregisterHotkeys();
		hotkeyListeners.add(new HotkeyListener(config::cyclePresetHotkey)
		{
			@Override
			public void hotkeyPressed()
			{
				SwingUtilities.invokeLater(() -> cycleNextPreset(null));
			}
		});
		hotkeyListeners.add(new HotkeyListener(config::toggleMinimalHotkey)
		{
			@Override
			public void hotkeyPressed()
			{
				SwingUtilities.invokeLater(() -> toggleMinimalMode(null));
			}
		});
		hotkeyListeners.add(new HotkeyListener(config::revertHotkey)
		{
			@Override
			public void hotkeyPressed()
			{
				SwingUtilities.invokeLater(() -> revertLastSwitch(null));
			}
		});
		hotkeyListeners.add(new HotkeyListener(config::quickPreset1Hotkey)
		{
			@Override
			public void hotkeyPressed()
			{
				SwingUtilities.invokeLater(() -> applyPresetByIndex(0));
			}
		});
		hotkeyListeners.add(new HotkeyListener(config::quickPreset2Hotkey)
		{
			@Override
			public void hotkeyPressed()
			{
				SwingUtilities.invokeLater(() -> applyPresetByIndex(1));
			}
		});
		hotkeyListeners.add(new HotkeyListener(config::quickPreset3Hotkey)
		{
			@Override
			public void hotkeyPressed()
			{
				SwingUtilities.invokeLater(() -> applyPresetByIndex(2));
			}
		});
		for (HotkeyListener listener : hotkeyListeners)
		{
			keyManager.registerKeyListener(listener);
		}
	}

	private void unregisterHotkeys()
	{
		for (HotkeyListener listener : hotkeyListeners)
		{
			keyManager.unregisterKeyListener(listener);
		}
		hotkeyListeners.clear();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		GameState gs = event.getGameState();
		if (gs == GameState.LOGIN_SCREEN || gs == GameState.CONNECTION_LOST)
		{
			liveContext = ContextSnapshot.loggedOut();
			cachedHasClueScroll = false;
			clueCheckDirty = true;
			contextDetector.resetDebounce();
			scheduleHeaderAndAutoRefresh();
		}
		else if (gs == GameState.LOGGED_IN)
		{
			clueCheckDirty = true;
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.INV)
		{
			clueCheckDirty = true;
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		contextTickCounter++;
		ContextSnapshot prev = liveContext;
		refreshContextNow();

		boolean contextChanged = prev.isLoggedIn() != liveContext.isLoggedIn()
			|| prev.getRegionId() != liveContext.getRegionId()
			|| prev.isInWilderness() != liveContext.isInWilderness()
			|| prev.isInRaid() != liveContext.isInRaid()
			|| prev.isOnSlayerTask() != liveContext.isOnSlayerTask()
			|| prev.isBankOpen() != liveContext.isBankOpen()
			|| prev.isHasClueScroll() != liveContext.isHasClueScroll();

		if (contextChanged || contextTickCounter % 10 == 0)
		{
			scheduleHeaderAndAutoRefresh();
		}

		if (config.enableAutoSwitch() && !autoSwitchPaused && liveContext.isLoggedIn())
		{
			List<OverlayPreset> snapshot = getPresetsSnapshot();
			OverlayPreset matched = ActivityContextDetector.matchHighestPriorityPreset(liveContext, snapshot);
			ActivityTrigger candidateTrigger = matched != null ? matched.getAutoTrigger() : ActivityTrigger.MANUAL_ONLY;
			ActivityTrigger stable = contextDetector.pollDebouncedTrigger(candidateTrigger, config.autoSwitchDebounceTicks());
			if (stable != null && matched != null && !matched.getId().equals(activePresetId))
			{
				final String targetId = matched.getId();
				SwingUtilities.invokeLater(() ->
				{
					if (running && config.enableAutoSwitch() && !autoSwitchPaused)
					{
						applyPreset(targetId, false, null);
					}
				});
			}
		}
	}

	@Subscribe
	public void onPluginChanged(PluginChanged event)
	{
		if (!applyingBatch && event.getPlugin() != this)
		{
			scheduleFullRefresh();
		}
	}

	@Subscribe
	public void onProfileChanged(ProfileChanged event)
	{
		if (!running)
		{
			return;
		}
		synchronized (presets)
		{
			presets.clear();
			presets.addAll(storage.loadPresets());
		}
		String loadedActive = storage.loadActivePresetId();
		if (loadedActive != null && findPresetById(loadedActive) == null)
		{
			loadedActive = null;
		}
		activePresetId = loadedActive;
		synchronized (rollbackStack)
		{
			rollbackStack.clear();
			rollbackStack.addAll(storage.loadRollbackStack());
		}
		originalBaseline = storage.loadOriginalBaseline();
		autoSwitchPaused = storage.loadAutoSwitchPaused();
		contextDetector.resetDebounce();
		final List<OverlayPreset> snap = getPresetsSnapshot();
		clientThread.invokeLater(() ->
		{
			if (running)
			{
				statusOverlay.rebuildMenuEntries(snap);
				refreshContextNow();
			}
		});
		scheduleFullRefresh();
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!PresetStorage.CONFIG_GROUP.equals(event.getGroup())
			|| INTERNAL_CONFIG_KEYS.contains(event.getKey()))
		{
			return;
		}
		if ("enableAutoSwitch".equals(event.getKey()))
		{
			contextDetector.resetDebounce();
			if (config.enableAutoSwitch())
			{
				setAutoSwitchPaused(false);
			}
		}
		scheduleFullRefresh();
	}

	@Subscribe
	public void onOverlayMenuClicked(OverlayMenuClicked event)
	{
		if (event.getOverlay() != statusOverlay)
		{
			return;
		}
		String option = event.getEntry().getOption();
		if (PresetStatusOverlay.MENU_REVERT.equals(option))
		{
			SwingUtilities.invokeLater(() -> revertLastSwitch(null));
			return;
		}
		if (PresetStatusOverlay.MENU_RESTORE_ORIGINAL.equals(option))
		{
			SwingUtilities.invokeLater(() -> restoreOriginalBaseline(null));
			return;
		}
		if (PresetStatusOverlay.MENU_RESET_POSITIONS.equals(option))
		{
			SwingUtilities.invokeLater(() -> resetAllOverlayPositions(null));
			return;
		}
		if (PresetStatusOverlay.MENU_TOGGLE_AUTO.equals(option))
		{
			toggleAutoSwitchEnabled();
			return;
		}
		if (option.startsWith(PresetStatusOverlay.MENU_SWITCH_PREFIX))
		{
			String presetId = statusOverlay.getPresetIdForMenuOption(option);
			if (presetId != null)
			{
				SwingUtilities.invokeLater(() -> applyPreset(presetId, true, null));
			}
		}
	}

	private void refreshContextNow()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			liveContext = ContextSnapshot.loggedOut();
			return;
		}

		if (clueCheckDirty)
		{
			clueCheckDirty = false;
			cachedHasClueScroll = detectClueInInventory();
		}

		Player local = client.getLocalPlayer();
		WorldView wv = client.getTopLevelWorldView();
		boolean inInstance = wv != null && wv.isInstance();
		int regionId = 0;
		if (local != null)
		{
			LocalPoint lp = local.getLocalLocation();
			WorldPoint wp = inInstance && lp != null
				? WorldPoint.fromLocalInstance(client, lp)
				: local.getWorldLocation();
			if (wp != null)
			{
				regionId = wp.getRegionID();
			}
		}

		boolean inWilderness = client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1;
		boolean inRaid = client.getVarbitValue(VarbitID.RAIDS_CLIENT_INDUNGEON) == 1
			|| client.getVarbitValue(VarbitID.TOB_CLIENT_PARTYSTATUS) == 2
			|| client.getVarbitValue(VarbitID.TOB_CLIENT_PARTYSTATUS) == 3
			|| client.getVarbitValue(VarbitID.TOA_CLIENT_PARTYSTATUS) > 0;
		boolean onSlayerTask = client.getVarpValue(VarPlayerID.SLAYER_COUNT) > 0;
		Widget bankWidget = client.getWidget(InterfaceID.Bankmain.ITEMS);
		boolean bankOpen = bankWidget != null && !bankWidget.isHidden();
		Actor interacting = local != null ? local.getInteracting() : null;
		boolean inCombat = interacting instanceof NPC
			? ((NPC) interacting).getCombatLevel() > 0
			: (inWilderness && interacting instanceof Player);

		liveContext = ContextSnapshot.builder()
			.loggedIn(true)
			.regionId(regionId)
			.inInstance(inInstance)
			.inWilderness(inWilderness)
			.inRaid(inRaid)
			.onSlayerTask(onSlayerTask)
			.bankOpen(bankOpen)
			.hasClueScroll(cachedHasClueScroll)
			.inCombat(inCombat)
			.build();
	}

	private boolean detectClueInInventory()
	{
		ItemContainer inv = client.getItemContainer(InventoryID.INV);
		if (inv == null)
		{
			return false;
		}
		for (Item item : inv.getItems())
		{
			if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
			{
				continue;
			}
			String name = itemManager.getItemComposition(itemManager.canonicalize(item.getId())).getName();
			if (ActivityContextDetector.isClueItemName(name))
			{
				return true;
			}
		}
		return false;
	}

	public List<OverlayPreset> getPresetsSnapshot()
	{
		synchronized (presets)
		{
			List<OverlayPreset> copy = new ArrayList<>(presets.size());
			for (OverlayPreset p : presets)
			{
				copy.add(p.copy());
			}
			return Collections.unmodifiableList(copy);
		}
	}

	@Nullable
	public OverlayPreset findPresetById(@Nullable String id)
	{
		if (id == null)
		{
			return null;
		}
		synchronized (presets)
		{
			OverlayPreset live = findLivePresetLocked(id);
			return live != null ? live.copy() : null;
		}
	}

	@Nullable
	private OverlayPreset findLivePresetLocked(@Nullable String id)
	{
		if (id == null)
		{
			return null;
		}
		for (OverlayPreset p : presets)
		{
			if (id.equals(p.getId()))
			{
				return p;
			}
		}
		return null;
	}

	@Nullable
	public OverlayPreset getActivePreset()
	{
		return findPresetById(activePresetId);
	}

	public List<PluginInfo> listManageablePlugins()
	{
		return presetApplier.listManageablePlugins();
	}

	public void applyPreset(String presetId, boolean manual, @Nullable Consumer<String> onFeedback)
	{
		OverlayPreset preset = findPresetById(presetId);
		if (preset == null)
		{
			return;
		}

		Runnable task = () -> {
			if (originalBaseline == null)
			{
				originalBaseline = presetApplier.captureFullBaseline();
				storage.saveOriginalBaseline(originalBaseline);
			}

			String prevActive = activePresetId;
			ApplyResult result;
			applyingBatch = true;
			try
			{
				result = presetApplier.applyPreset(preset, prevActive, statusOverlay);
			}
			finally
			{
				applyingBatch = false;
			}
			if (result.getRollback() != null)
			{
				synchronized (rollbackStack)
				{
					rollbackStack.push(result.getRollback());
					while (rollbackStack.size() > PresetStorage.MAX_UNDO_DEPTH)
					{
						rollbackStack.removeLast();
					}
					storage.saveRollbackStack(rollbackStack);
				}
			}
			activePresetId = preset.getId();
			storage.saveActivePresetId(activePresetId);

			if (manual && config.enableAutoSwitch() && config.pauseAutoOnManualSwitch())
			{
				autoSwitchPaused = true;
				storage.saveAutoSwitchPaused(true);
			}
			else if (!manual)
			{
				contextDetector.markTriggerCommitted(preset.getAutoTrigger());
			}

			String summary = formatApplySummary(preset.getName(), result);
			recordLastAction(summary, formatDetailsTooltip(result));
			if (config.showChatNotification())
			{
				sendChatMessage(summary);
			}
			if (onFeedback != null)
			{
				onFeedback.accept(summary);
			}
			scheduleFullRefresh();
		};

		if (SwingUtilities.isEventDispatchThread())
		{
			task.run();
		}
		else
		{
			SwingUtilities.invokeLater(task);
		}
	}

	public int getUndoDepth()
	{
		synchronized (rollbackStack)
		{
			return rollbackStack.size();
		}
	}

	public boolean hasOriginalBaseline()
	{
		PresetRollback base = originalBaseline;
		return base != null && !base.isEmpty();
	}

	public void revertLastSwitch(@Nullable Consumer<String> onFeedback)
	{
		PresetRollback rb;
		synchronized (rollbackStack)
		{
			rb = rollbackStack.peek();
		}
		if (rb == null || rb.isEmpty())
		{
			if (onFeedback != null)
			{
				onFeedback.accept("Nothing to undo");
			}
			return;
		}

		Runnable task = () -> {
			PresetRollback popped;
			synchronized (rollbackStack)
			{
				popped = rollbackStack.poll();
				storage.saveRollbackStack(rollbackStack);
			}
			if (popped == null || popped.isEmpty())
			{
				return;
			}

			ApplyResult result;
			applyingBatch = true;
			try
			{
				result = presetApplier.revert(popped, statusOverlay);
			}
			finally
			{
				applyingBatch = false;
			}
			String restoredActive = popped.getPreviousActivePresetId();
			if (restoredActive != null && findPresetById(restoredActive) == null)
			{
				restoredActive = null;
			}
			activePresetId = restoredActive;
			storage.saveActivePresetId(activePresetId);
			contextDetector.resetDebounce();

			// Pause Auto-Switch so it never overrides the user's manual Undo 3 ticks later
			if (config.enableAutoSwitch())
			{
				autoSwitchPaused = true;
				storage.saveAutoSwitchPaused(true);
			}

			String summary = String.format(Locale.US, "Undid %s (+%d / -%d / %d pos)",
				popped.getAppliedPresetName(),
				result.getEnabledCount(), result.getDisabledCount(), result.getOverlayKeysChanged());
			recordLastAction(summary, formatDetailsTooltip(result));
			if (config.showChatNotification())
			{
				sendChatMessage(summary);
			}
			if (onFeedback != null)
			{
				onFeedback.accept(summary);
			}
			scheduleFullRefresh();
		};

		if (SwingUtilities.isEventDispatchThread())
		{
			task.run();
		}
		else
		{
			SwingUtilities.invokeLater(task);
		}
	}

	public void restoreOriginalBaseline(@Nullable Consumer<String> onFeedback)
	{
		PresetRollback baseline = originalBaseline;
		if (baseline == null || baseline.isEmpty())
		{
			if (onFeedback != null)
			{
				onFeedback.accept("No baseline saved yet");
			}
			return;
		}

		Runnable task = () -> {
			ApplyResult result;
			applyingBatch = true;
			try
			{
				result = presetApplier.revert(baseline, statusOverlay);
			}
			finally
			{
				applyingBatch = false;
			}
			activePresetId = null;
			storage.saveActivePresetId(null);
			synchronized (rollbackStack)
			{
				rollbackStack.clear();
				storage.saveRollbackStack(rollbackStack);
			}
			contextDetector.resetDebounce();

			if (config.enableAutoSwitch())
			{
				autoSwitchPaused = true;
				storage.saveAutoSwitchPaused(true);
			}

			String summary = String.format(Locale.US, "Restored Original (+%d / -%d / %d pos)",
				result.getEnabledCount(), result.getDisabledCount(), result.getOverlayKeysChanged());
			recordLastAction(summary, formatDetailsTooltip(result));
			if (config.showChatNotification())
			{
				sendChatMessage(summary);
			}
			if (onFeedback != null)
			{
				onFeedback.accept(summary);
			}
			scheduleFullRefresh();
		};

		if (SwingUtilities.isEventDispatchThread())
		{
			task.run();
		}
		else
		{
			SwingUtilities.invokeLater(task);
		}
	}

	public void updateOriginalBaseline(@Nullable Consumer<String> onFeedback)
	{
		Runnable task = () -> {
			originalBaseline = presetApplier.captureFullBaseline();
			storage.saveOriginalBaseline(originalBaseline);
			String summary = "Saved current setup as Original Baseline";
			if (onFeedback != null)
			{
				onFeedback.accept(summary);
			}
			scheduleFullRefresh();
		};

		if (SwingUtilities.isEventDispatchThread())
		{
			task.run();
		}
		else
		{
			SwingUtilities.invokeLater(task);
		}
	}

	public void resetAllOverlayPositions(@Nullable Consumer<String> onFeedback)
	{
		Runnable task = () -> {
			OverlayLayoutEngine.ResetResult res = layoutEngine.resetAllOverlayPositionsDetailed(statusOverlay);
			int removed = res.getRemovedCount();
			String restartNote = res.getSnapCornerCount() > 0
				? " (restart RuneLite to reset snap corners)"
				: "";
			String summary = removed > 0
				? "Reset " + removed + " UI position keys" + restartNote
				: "All overlays already at defaults";
			recordLastAction(summary, removed > 0
				? "Cleared " + removed + " RuneLite overlay/widget position keys and reloaded layout." + restartNote
				: "No custom overlay or widget position keys were stored.");
			if (config.showChatNotification())
			{
				sendChatMessage(summary);
			}
			if (onFeedback != null)
			{
				onFeedback.accept(summary);
			}
			scheduleFullRefresh();
		};

		if (SwingUtilities.isEventDispatchThread())
		{
			task.run();
		}
		else
		{
			SwingUtilities.invokeLater(task);
		}
	}

	public void cycleNextPreset(@Nullable Consumer<String> onFeedback)
	{
		List<OverlayPreset> list = getPresetsSnapshot();
		if (list.isEmpty())
		{
			return;
		}
		int idx = -1;
		for (int i = 0; i < list.size(); i++)
		{
			if (list.get(i).getId().equals(activePresetId))
			{
				idx = i;
				break;
			}
		}
		OverlayPreset next = list.get((idx + 1) % list.size());
		applyPreset(next.getId(), true, onFeedback);
	}

	public void toggleMinimalMode(@Nullable Consumer<String> onFeedback)
	{
		if (DefaultPresets.ID_MINIMAL.equals(activePresetId))
		{
			PresetRollback top;
			synchronized (rollbackStack)
			{
				top = rollbackStack.peek();
			}
			boolean topIsMinimal = top != null && !top.isEmpty()
				&& (DefaultPresets.ID_MINIMAL.equals(top.getAppliedPresetId())
					|| "Clean / Minimal".equals(top.getAppliedPresetName()));
			if (topIsMinimal)
			{
				revertLastSwitch(onFeedback);
			}
			else if (onFeedback != null)
			{
				onFeedback.accept("Already Minimal (pick another preset or Original)");
			}
		}
		else if (findPresetById(DefaultPresets.ID_MINIMAL) != null)
		{
			applyPreset(DefaultPresets.ID_MINIMAL, true, onFeedback);
		}
	}

	private void applyPresetByIndex(int index)
	{
		List<OverlayPreset> list = getPresetsSnapshot();
		if (index >= 0 && index < list.size())
		{
			applyPreset(list.get(index).getId(), true, null);
		}
	}

	public int captureOverlayPositionsForPreset(String presetId)
	{
		Map<String, String> layout = layoutEngine.captureCurrentLayout();
		synchronized (presets)
		{
			OverlayPreset preset = findLivePresetLocked(presetId);
			if (preset == null)
			{
				return 0;
			}
			preset.setOverlayPositions(layout);
			preset.setPositionsCaptured(true);
			preset.setApplyOverlayPositions(true);
		}
		persistPresets();
		scheduleFullRefresh();
		return layout.size();
	}

	public void clearOverlayPositionsForPreset(String presetId)
	{
		synchronized (presets)
		{
			OverlayPreset preset = findLivePresetLocked(presetId);
			if (preset == null)
			{
				return;
			}
			preset.setOverlayPositions(Collections.emptyMap());
			preset.setPositionsCaptured(false);
		}
		persistPresets();
		scheduleFullRefresh();
	}

	public void setApplyOverlayPositions(String presetId, boolean apply)
	{
		synchronized (presets)
		{
			OverlayPreset preset = findLivePresetLocked(presetId);
			if (preset == null)
			{
				return;
			}
			preset.setApplyOverlayPositions(apply);
		}
		persistPresets();
		scheduleFullRefresh();
	}

	public void setPluginRule(String presetId, String pluginKey, PluginToggleState state)
	{
		if (PluginSafetyGuard.isProtectedKey(pluginKey))
		{
			return;
		}
		synchronized (presets)
		{
			OverlayPreset preset = findLivePresetLocked(presetId);
			if (preset == null)
			{
				return;
			}
			preset.setPluginState(PluginSafetyGuard.normalizeKey(pluginKey), state);
		}
		persistPresets();
		scheduleFullRefresh();
	}

	public int importEnabledPluginsIntoPreset(String presetId)
	{
		Map<String, PluginToggleState> captured = presetApplier.captureCurrentEnabledPlugins();
		synchronized (presets)
		{
			OverlayPreset preset = findLivePresetLocked(presetId);
			if (preset == null)
			{
				return 0;
			}
			for (Map.Entry<String, PluginToggleState> e : captured.entrySet())
			{
				preset.setPluginState(e.getKey(), e.getValue());
			}
		}
		persistPresets();
		scheduleFullRefresh();
		return captured.size();
	}

	public void setAutoTriggerForPreset(String presetId, ActivityTrigger trigger)
	{
		synchronized (presets)
		{
			OverlayPreset preset = findLivePresetLocked(presetId);
			if (preset == null)
			{
				return;
			}
			preset.setAutoTrigger(trigger);
		}
		contextDetector.resetDebounce();
		persistPresets();
		scheduleFullRefresh();
	}

	public OverlayPreset createCustomPreset(String name, boolean capturePositions)
	{
		String cleanName = (name != null && !name.trim().isEmpty()) ? name.trim() : "Custom Preset";
		String id = "custom-" + UUID.randomUUID().toString().substring(0, 8);
		Map<String, String> pos = capturePositions ? layoutEngine.captureCurrentLayout() : Collections.emptyMap();
		OverlayPreset created = new OverlayPreset(
			id,
			cleanName,
			"Custom",
			"Custom overlay layout and plugin preset.",
			false,
			true,
			ActivityTrigger.MANUAL_ONLY,
			Collections.emptyMap(),
			pos
		);
		created.setPositionsCaptured(capturePositions);
		synchronized (presets)
		{
			presets.add(created);
		}
		persistPresets();
		scheduleFullRefresh();
		return created.copy();
	}

	@Nullable
	public OverlayPreset clonePreset(String sourceId)
	{
		OverlayPreset copy;
		synchronized (presets)
		{
			OverlayPreset source = findLivePresetLocked(sourceId);
			if (source == null)
			{
				return null;
			}
			String id = "custom-" + UUID.randomUUID().toString().substring(0, 8);
			copy = source.copyWith(id, source.getName() + " Copy", false);
			copy.setAutoTrigger(ActivityTrigger.MANUAL_ONLY);
			presets.add(copy);
		}
		persistPresets();
		scheduleFullRefresh();
		return copy.copy();
	}

	public void renamePreset(String presetId, String newName)
	{
		if (newName == null || newName.trim().isEmpty())
		{
			return;
		}
		synchronized (presets)
		{
			OverlayPreset preset = findLivePresetLocked(presetId);
			if (preset == null)
			{
				return;
			}
			preset.setName(newName.trim());
		}
		persistPresets();
		scheduleFullRefresh();
	}

	public boolean deleteCustomPreset(String presetId)
	{
		synchronized (presets)
		{
			OverlayPreset target = findLivePresetLocked(presetId);
			if (target == null || target.isBuiltIn())
			{
				return false;
			}
			presets.remove(target);
		}
		if (presetId.equals(activePresetId))
		{
			activePresetId = null;
			storage.saveActivePresetId(null);
		}
		synchronized (rollbackStack)
		{
			boolean stackModified = false;
			List<PresetRollback> scrubbed = new ArrayList<>(rollbackStack.size());
			for (PresetRollback rb : rollbackStack)
			{
				if (presetId.equals(rb.getPreviousActivePresetId()))
				{
					scrubbed.add(new PresetRollback(
						null,
						rb.getAppliedPresetId(),
						rb.getAppliedPresetName(),
						rb.getCapturedAtEpochMs(),
						rb.getPreviousPluginStates(),
						rb.isOverlayPositionsModified(),
						rb.getPreviousOverlayPositions()
					));
					stackModified = true;
				}
				else
				{
					scrubbed.add(rb);
				}
			}
			if (stackModified)
			{
				rollbackStack.clear();
				rollbackStack.addAll(scrubbed);
				storage.saveRollbackStack(rollbackStack);
			}
		}
		persistPresets();
		scheduleFullRefresh();
		return true;
	}

	public void resetDefaultPresets()
	{
		synchronized (presets)
		{
			presets.clear();
			presets.addAll(DefaultPresets.createDefaults());
		}
		if (activePresetId != null && findPresetById(activePresetId) == null)
		{
			activePresetId = null;
			storage.saveActivePresetId(null);
		}
		synchronized (rollbackStack)
		{
			if (!rollbackStack.isEmpty())
			{
				rollbackStack.clear();
				storage.saveRollbackStack(rollbackStack);
			}
		}
		contextDetector.resetDebounce();
		persistPresets();
		scheduleFullRefresh();
	}

	public void setAutoSwitchPaused(boolean paused)
	{
		this.autoSwitchPaused = paused;
		storage.saveAutoSwitchPaused(paused);
		if (!paused)
		{
			contextDetector.resetDebounce();
		}
		scheduleFullRefresh();
	}

	public void toggleAutoSwitchEnabled()
	{
		boolean next = !config.enableAutoSwitch();
		configManager.setConfiguration(PresetStorage.CONFIG_GROUP, "enableAutoSwitch", Boolean.toString(next));
		if (next)
		{
			setAutoSwitchPaused(false);
		}
	}

	private void persistPresets()
	{
		List<OverlayPreset> snap = getPresetsSnapshot();
		storage.savePresets(snap);
		clientThread.invokeLater(() ->
		{
			if (running)
			{
				statusOverlay.rebuildMenuEntries(snap);
			}
		});
	}

	private void recordLastAction(String summary, String tooltip)
	{
		this.lastActionSummary = summary;
		this.lastActionTooltip = tooltip;
	}

	private static String formatApplySummary(String name, ApplyResult res)
	{
		if (!res.hasAnyChanges())
		{
			return name + " (no changes needed)";
		}
		return String.format(Locale.US, "%s (+%d / -%d / %d pos)",
			name, res.getEnabledCount(), res.getDisabledCount(), res.getOverlayKeysChanged());
	}

	private static String formatDetailsTooltip(ApplyResult res)
	{
		StringBuilder sb = new StringBuilder();
		if (!res.getEnabledNames().isEmpty())
		{
			sb.append("Enabled: ").append(String.join(", ", res.getEnabledNames()));
		}
		if (!res.getDisabledNames().isEmpty())
		{
			if (sb.length() > 0)
			{
				sb.append(" | ");
			}
			sb.append("Disabled: ").append(String.join(", ", res.getDisabledNames()));
		}
		if (res.getOverlayKeysChanged() > 0)
		{
			if (sb.length() > 0)
			{
				sb.append(" | ");
			}
			sb.append("Positions updated: ").append(res.getOverlayKeysChanged());
		}
		return sb.length() > 0 ? sb.toString() : "All matching plugins and overlay positions were already in this state.";
	}

	private void sendChatMessage(String text)
	{
		String msg = new ChatMessageBuilder()
			.append(ChatColorType.HIGHLIGHT)
			.append("[Overlay Presets] ")
			.append(ChatColorType.NORMAL)
			.append(text)
			.build();
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.CONSOLE)
			.runeLiteFormattedMessage(msg)
			.build());
	}

	private void scheduleFullRefresh()
	{
		ActivityOverlayPresetsPanel target = panel;
		if (running && target != null)
		{
			SwingUtilities.invokeLater(target::refresh);
		}
	}

	private void scheduleHeaderAndAutoRefresh()
	{
		ActivityOverlayPresetsPanel target = panel;
		if (running && target != null)
		{
			SwingUtilities.invokeLater(target::refreshLiveContext);
		}
	}
}
