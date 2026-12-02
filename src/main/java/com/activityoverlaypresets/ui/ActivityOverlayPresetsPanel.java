package com.activityoverlaypresets.ui;

import com.activityoverlaypresets.ActivityOverlayPresetsConfig;
import com.activityoverlaypresets.ActivityOverlayPresetsPlugin;
import com.activityoverlaypresets.logic.ActivityContextDetector;
import com.activityoverlaypresets.logic.ActivityContextDetector.ContextSnapshot;
import com.activityoverlaypresets.logic.PresetApplier.PluginInfo;
import com.activityoverlaypresets.logic.PresetStorage;
import com.activityoverlaypresets.model.ActivityTrigger;
import com.activityoverlaypresets.model.OverlayPreset;
import com.activityoverlaypresets.model.PluginToggleState;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

public class ActivityOverlayPresetsPanel extends PluginPanel
{
	private static final Color CARD_BG = new Color(34, 34, 34);
	private static final Color CARD_ALT_BG = new Color(42, 42, 42);
	private static final Color BORDER_MUTED = new Color(58, 58, 58);
	private static final Color GOLD = new Color(240, 198, 92);
	private static final Color SKY = new Color(110, 194, 255);
	private static final Color GOOD = new Color(86, 206, 126);
	private static final Color WARN = new Color(235, 95, 85);
	private static final Color AMBER = new Color(238, 174, 72);
	private static final Color TEXT_MUTED = new Color(165, 165, 165);
	private static final Color TAB_ACTIVE = new Color(62, 74, 92);
	private static final Color TAB_IDLE = new Color(42, 42, 42);

	private enum PluginFilter
	{
		ALL("All"),
		MANAGED("Rules"),
		ON_ONLY("On"),
		OFF_ONLY("Off");

		final String label;

		PluginFilter(String label)
		{
			this.label = label;
		}
	}

	private final ActivityOverlayPresetsPlugin plugin;
	private final ActivityOverlayPresetsConfig config;
	private final PresetStorage storage;

	private final JLabel activeBadge = new JLabel("No Preset");
	private final JLabel contextLabel = new JLabel("Logged Out");
	private final JButton revertBtn = makePillButton("Undo", CARD_ALT_BG, TEXT_MUTED, 2);
	private final JButton originalBtn = makePillButton("Original", CARD_ALT_BG, TEXT_MUTED, 2);
	private final JButton resetPosBtn = makePillButton("Reset Pos", new Color(62, 36, 36), WARN, 2);
	private final JButton autoPillBtn = makePillButton("Auto: Off", CARD_ALT_BG, TEXT_MUTED, 2);
	private final JLabel statusBarLabel = new JLabel(" ");

	private final JButton[] tabButtons = new JButton[3];
	private final JPanel contentRoot = new JPanel(new BorderLayout());

	// Persistent controls so inputs and combos never lose focus across refreshes
	private final JTextField newPresetNameField = new PlaceholderTextField("New preset name...");
	private final JComboBox<OverlayPreset> editPresetCombo = new JComboBox<>();
	private final JTextField renameField = new PlaceholderTextField("Rename preset...");
	private final JTextField pluginSearchField = new PlaceholderTextField("Search installed plugins...");
	private final JButton[] pluginFilterButtons = new JButton[PluginFilter.values().length];

	private final ViewportWidthPanel presetsBodyPanel = new ViewportWidthPanel();
	private final ViewportWidthPanel presetsCardsPanel = new ViewportWidthPanel();
	private final ViewportWidthPanel editBodyPanel = new ViewportWidthPanel();
	private final ViewportWidthPanel autoBodyPanel = new ViewportWidthPanel();
	private final JPanel liveContextCardHolder = new JPanel(new BorderLayout());
	private final Timer toastClearTimer;

	private JPanel createAndResetCard;
	private JScrollPane activeScrollPane;
	private int activeTabIndex;
	private String editingPresetId;
	private PluginFilter activePluginFilter = PluginFilter.ALL;
	private boolean suppressComboEvents;
	private boolean disposed;
	private String activeToastText;
	private long toastExpiresAtMs;

	public ActivityOverlayPresetsPanel(
		ActivityOverlayPresetsPlugin plugin,
		ActivityOverlayPresetsConfig config,
		PresetStorage storage)
	{
		super(false);
		this.plugin = plugin;
		this.config = config;
		this.storage = storage;

		this.activeTabIndex = storage.loadSelectedTab();

		this.toastClearTimer = new Timer(3500, e ->
		{
			if (!disposed)
			{
				activeToastText = null;
				toastExpiresAtMs = 0L;
				updateHeaderState();
			}
		});
		this.toastClearTimer.setRepeats(false);

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		add(buildHeader(), BorderLayout.NORTH);
		add(contentRoot, BorderLayout.CENTER);

		initPersistentControls();
		switchTab(activeTabIndex, false);
		refresh();
	}

	public void dispose()
	{
		disposed = true;
		toastClearTimer.stop();
	}

	private JPanel buildHeader()
	{
		JPanel header = new JPanel();
		header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
		header.setBackground(ColorScheme.DARK_GRAY_COLOR);
		header.setBorder(new EmptyBorder(8, 8, 4, 8));

		JPanel titleRow = new JPanel(new BorderLayout(6, 0));
		titleRow.setOpaque(false);
		titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);

		JLabel title = new JLabel("Overlay Presets");
		title.setFont(FontManager.getRunescapeBoldFont().deriveFont(15f));
		title.setForeground(Color.WHITE);

		activeBadge.setFont(FontManager.getRunescapeSmallFont());
		activeBadge.setOpaque(true);
		activeBadge.setBackground(CARD_ALT_BG);
		activeBadge.setForeground(TEXT_MUTED);
		activeBadge.setBorder(new EmptyBorder(2, 6, 2, 6));

		titleRow.add(title, BorderLayout.WEST);
		titleRow.add(activeBadge, BorderLayout.EAST);
		header.add(titleRow);
		header.add(Box.createVerticalStrut(4));

		JPanel subRow = new JPanel(new BorderLayout(4, 0));
		subRow.setOpaque(false);
		subRow.setAlignmentX(Component.LEFT_ALIGNMENT);

		contextLabel.setFont(FontManager.getRunescapeSmallFont());
		contextLabel.setForeground(TEXT_MUTED);
		subRow.add(contextLabel, BorderLayout.CENTER);
		header.add(subRow);
		header.add(Box.createVerticalStrut(4));

		JPanel quickGrid = new JPanel(new GridLayout(2, 2, 4, 4));
		quickGrid.setOpaque(false);
		quickGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

		revertBtn.setToolTipText("Undo the most recent preset switch (steps back through undo history)");
		revertBtn.addActionListener(e -> plugin.revertLastSwitch(this::showToast));

		originalBtn.setToolTipText("Restore your original plugin setup and overlay positions captured before switching presets");
		originalBtn.addActionListener(e -> plugin.restoreOriginalBaseline(this::showToast));

		resetPosBtn.setToolTipText("Snap all Alt+Dragged overlays, Minimap, XP Tracker, and snap corners back to RuneLite defaults");
		resetPosBtn.addActionListener(e -> {
			int confirm = JOptionPane.showConfirmDialog(
				this,
				"Reset all RuneLite overlay and widget positions (including Minimap, XP Tracker, and HUD boxes) back to stock defaults?",
				"Reset All Overlay Positions",
				JOptionPane.YES_NO_OPTION
			);
			if (confirm == JOptionPane.YES_OPTION)
			{
				plugin.resetAllOverlayPositions(this::showToast);
			}
		});

		autoPillBtn.setToolTipText("Toggle or resume automatic activity switching");
		autoPillBtn.addActionListener(e -> {
			if (!config.enableAutoSwitch())
			{
				plugin.toggleAutoSwitchEnabled();
				showToast("Auto-Switch enabled");
			}
			else if (plugin.isAutoSwitchPaused())
			{
				plugin.setAutoSwitchPaused(false);
				showToast("Auto-Switch resumed");
			}
			else
			{
				plugin.setAutoSwitchPaused(true);
				showToast("Auto-Switch paused");
			}
		});

		quickGrid.add(revertBtn);
		quickGrid.add(originalBtn);
		quickGrid.add(resetPosBtn);
		quickGrid.add(autoPillBtn);
		header.add(quickGrid);
		header.add(Box.createVerticalStrut(6));

		JPanel tabsRow = new JPanel(new GridLayout(1, 3, 4, 0));
		tabsRow.setOpaque(false);
		tabsRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		String[] titles = {"Presets", "Edit", "Auto"};
		for (int i = 0; i < titles.length; i++)
		{
			final int idx = i;
			JButton btn = makePillButton(titles[i], TAB_IDLE, Color.LIGHT_GRAY, 5);
			btn.addActionListener(e -> switchTab(idx, true));
			tabButtons[i] = btn;
			tabsRow.add(btn);
		}
		header.add(tabsRow);

		statusBarLabel.setFont(FontManager.getRunescapeSmallFont());
		statusBarLabel.setForeground(SKY);
		statusBarLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		statusBarLabel.setBorder(new EmptyBorder(4, 2, 0, 2));
		header.add(statusBarLabel);

		return header;
	}

	private void initPersistentControls()
	{
		styleTextField(newPresetNameField, "Enter name for a new custom preset");
		styleTextField(renameField, "Rename the selected preset");
		styleTextField(pluginSearchField, "Filter installed plugins by name");

		pluginSearchField.getDocument().addDocumentListener(new SimpleDocListener(() -> {
			if (activeTabIndex == 1)
			{
				rebuildEditBody();
			}
		}));

		editPresetCombo.setBackground(CARD_BG);
		editPresetCombo.setForeground(Color.WHITE);
		editPresetCombo.setFont(FontManager.getRunescapeSmallFont());
		editPresetCombo.addActionListener(e -> {
			if (suppressComboEvents)
			{
				return;
			}
			OverlayPreset picked = (OverlayPreset) editPresetCombo.getSelectedItem();
			if (picked != null)
			{
				editingPresetId = picked.getId();
				renameField.setText(picked.getName());
				rebuildEditBody();
			}
		});

		PluginFilter[] filters = PluginFilter.values();
		for (int i = 0; i < filters.length; i++)
		{
			final PluginFilter f = filters[i];
			JButton btn = makePillButton(f.label, CARD_ALT_BG, TEXT_MUTED, 2);
			btn.addActionListener(e -> {
				activePluginFilter = f;
				updateFilterButtonStyles();
				rebuildEditBody();
			});
			pluginFilterButtons[i] = btn;
		}
		updateFilterButtonStyles();

		presetsCardsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
		createAndResetCard = buildCreateAndResetCard();
		presetsBodyPanel.add(presetsCardsPanel);
		presetsBodyPanel.add(createAndResetCard);
	}

	private void updateFilterButtonStyles()
	{
		PluginFilter[] filters = PluginFilter.values();
		for (int i = 0; i < filters.length; i++)
		{
			boolean sel = filters[i] == activePluginFilter;
			pluginFilterButtons[i].setBackground(sel ? TAB_ACTIVE : CARD_ALT_BG);
			pluginFilterButtons[i].setForeground(sel ? GOLD : TEXT_MUTED);
		}
	}

	private void switchTab(int index, boolean persist)
	{
		this.activeTabIndex = Math.max(0, Math.min(2, index));
		if (persist)
		{
			storage.saveSelectedTab(activeTabIndex);
		}
		for (int i = 0; i < tabButtons.length; i++)
		{
			boolean active = i == activeTabIndex;
			tabButtons[i].setBackground(active ? TAB_ACTIVE : TAB_IDLE);
			tabButtons[i].setForeground(active ? GOLD : Color.LIGHT_GRAY);
		}

		contentRoot.removeAll();
		if (activeTabIndex == 0)
		{
			activeScrollPane = wrapScroll(presetsBodyPanel);
			contentRoot.add(activeScrollPane, BorderLayout.CENTER);
		}
		else if (activeTabIndex == 1)
		{
			contentRoot.add(buildEditTabShell(), BorderLayout.CENTER);
		}
		else
		{
			activeScrollPane = wrapScroll(autoBodyPanel);
			contentRoot.add(activeScrollPane, BorderLayout.CENTER);
		}

		refresh();
		contentRoot.revalidate();
		contentRoot.repaint();
	}

	private JPanel buildEditTabShell()
	{
		JPanel shell = new JPanel(new BorderLayout(0, 4));
		shell.setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel top = new JPanel();
		top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
		top.setBackground(ColorScheme.DARK_GRAY_COLOR);
		top.setBorder(new EmptyBorder(4, 8, 4, 8));

		JPanel comboRow = new JPanel(new BorderLayout(4, 0));
		comboRow.setOpaque(false);
		comboRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		comboRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		comboRow.add(editPresetCombo, BorderLayout.CENTER);

		JPanel comboActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
		comboActions.setOpaque(false);

		JButton applyEditBtn = makePillButton("Apply", new Color(34, 68, 46), GOOD, 2);
		applyEditBtn.setToolTipText("Apply this preset and any rule changes right now");
		applyEditBtn.addActionListener(e -> {
			OverlayPreset target = resolveEditingPreset();
			if (target != null)
			{
				plugin.applyPreset(target.getId(), true, this::showToast);
			}
		});

		JButton cloneBtn = makePillButton("Clone", CARD_ALT_BG, SKY, 2);
		cloneBtn.setToolTipText("Duplicate this preset as a custom preset");
		cloneBtn.addActionListener(e -> {
			OverlayPreset target = resolveEditingPreset();
			if (target != null)
			{
				OverlayPreset copy = plugin.clonePreset(target.getId());
				if (copy != null)
				{
					editingPresetId = copy.getId();
					showToast("Cloned \"" + copy.getName() + "\"");
					refresh();
				}
			}
		});
		comboActions.add(applyEditBtn);
		comboActions.add(cloneBtn);
		comboRow.add(comboActions, BorderLayout.EAST);
		top.add(comboRow);
		top.add(Box.createVerticalStrut(4));

		JPanel renameRow = new JPanel(new BorderLayout(4, 0));
		renameRow.setOpaque(false);
		renameRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		renameRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 25));
		renameRow.add(renameField, BorderLayout.CENTER);

		JPanel renameActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
		renameActions.setOpaque(false);

		JButton saveNameBtn = makePillButton("Rename", CARD_ALT_BG, GOLD, 2);
		saveNameBtn.addActionListener(e -> {
			OverlayPreset target = resolveEditingPreset();
			String txt = renameField.getText().trim();
			if (target != null && !txt.isEmpty())
			{
				plugin.renamePreset(target.getId(), txt);
				showToast("Renamed to \"" + txt + "\"");
			}
		});

		JButton deleteBtn = makePillButton("Del", new Color(62, 34, 34), WARN, 2);
		deleteBtn.setToolTipText("Delete custom preset");
		deleteBtn.addActionListener(e -> {
			OverlayPreset target = resolveEditingPreset();
			if (target == null)
			{
				return;
			}
			if (target.isBuiltIn())
			{
				showToast("Built-in presets cannot be deleted");
				return;
			}
			plugin.deleteCustomPreset(target.getId());
			editingPresetId = null;
			showToast("Deleted \"" + target.getName() + "\"");
		});

		renameActions.add(saveNameBtn);
		renameActions.add(deleteBtn);
		renameRow.add(renameActions, BorderLayout.EAST);
		top.add(renameRow);
		top.add(Box.createVerticalStrut(5));

		pluginSearchField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		pluginSearchField.setAlignmentX(Component.LEFT_ALIGNMENT);
		top.add(pluginSearchField);
		top.add(Box.createVerticalStrut(4));

		JPanel filterRow = new JPanel(new GridLayout(1, pluginFilterButtons.length, 4, 0));
		filterRow.setOpaque(false);
		filterRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		filterRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		for (JButton b : pluginFilterButtons)
		{
			filterRow.add(b);
		}
		top.add(filterRow);

		shell.add(top, BorderLayout.NORTH);
		activeScrollPane = wrapScroll(editBodyPanel);
		shell.add(activeScrollPane, BorderLayout.CENTER);
		return shell;
	}

	public void refreshLiveContext()
	{
		if (disposed)
		{
			return;
		}
		updateHeaderState();
		if (activeTabIndex == 2)
		{
			updateLiveContextCard();
		}
	}

	public void refresh()
	{
		if (disposed)
		{
			return;
		}
		int savedScroll = activeScrollPane != null ? activeScrollPane.getVerticalScrollBar().getValue() : 0;
		updateHeaderState();
		syncEditPresetCombo();

		if (activeTabIndex == 0)
		{
			rebuildPresetsBody();
		}
		else if (activeTabIndex == 1)
		{
			rebuildEditBody();
		}
		else
		{
			rebuildAutoBody();
		}

		if (activeScrollPane != null && savedScroll > 0)
		{
			final JScrollPane scroll = activeScrollPane;
			final int pos = savedScroll;
			SwingUtilities.invokeLater(() -> scroll.getVerticalScrollBar().setValue(pos));
		}
	}

	private void updateHeaderState()
	{
		OverlayPreset active = plugin.getActivePreset();
		if (active != null)
		{
			activeBadge.setText(clip(active.getName(), 16));
			activeBadge.setForeground(GOLD);
			activeBadge.setBackground(new Color(54, 48, 30));
		}
		else
		{
			activeBadge.setText("No Preset");
			activeBadge.setForeground(TEXT_MUTED);
			activeBadge.setBackground(CARD_ALT_BG);
		}

		ContextSnapshot ctx = plugin.getLiveContext();
		if (!ctx.isLoggedIn())
		{
			contextLabel.setText("Detected: Logged Out");
			contextLabel.setForeground(TEXT_MUTED);
		}
		else
		{
			ActivityTrigger primary = ActivityContextDetector.primaryTrigger(ctx);
			String label = primary != ActivityTrigger.MANUAL_ONLY ? primary.getDisplayName() : "Free Roam";
			contextLabel.setText("Detected: " + clip(label, 22));
			contextLabel.setForeground(SKY);
			contextLabel.setToolTipText("Detected: " + label + " (Region " + ctx.getRegionId() + ")");
		}

		int undoDepth = plugin.getUndoDepth();
		boolean canRevert = undoDepth > 0;
		revertBtn.setText(canRevert ? "Undo (" + undoDepth + ")" : "Undo");
		revertBtn.setEnabled(canRevert);
		revertBtn.setForeground(canRevert ? AMBER : TEXT_MUTED);
		revertBtn.setBackground(canRevert ? new Color(64, 48, 28) : CARD_ALT_BG);

		boolean hasBaseline = plugin.hasOriginalBaseline();
		originalBtn.setEnabled(hasBaseline);
		originalBtn.setForeground(hasBaseline ? SKY : TEXT_MUTED);
		originalBtn.setBackground(hasBaseline ? new Color(28, 50, 68) : CARD_ALT_BG);

		if (activeToastText != null && System.currentTimeMillis() < toastExpiresAtMs)
		{
			statusBarLabel.setText(clip(activeToastText, 31));
			statusBarLabel.setToolTipText(activeToastText);
		}
		else
		{
			activeToastText = null;
			String lastSummary = plugin.getLastActionSummary();
			if (lastSummary != null && !lastSummary.isEmpty())
			{
				statusBarLabel.setText(clip(lastSummary, 31));
				statusBarLabel.setToolTipText(plugin.getLastActionTooltip());
			}
		}

		if (!config.enableAutoSwitch())
		{
			autoPillBtn.setText("Auto: Off");
			autoPillBtn.setForeground(TEXT_MUTED);
			autoPillBtn.setBackground(CARD_ALT_BG);
		}
		else if (plugin.isAutoSwitchPaused())
		{
			autoPillBtn.setText("Auto: Paused");
			autoPillBtn.setForeground(AMBER);
			autoPillBtn.setBackground(new Color(64, 48, 28));
		}
		else
		{
			autoPillBtn.setText("Auto: On");
			autoPillBtn.setForeground(GOOD);
			autoPillBtn.setBackground(new Color(32, 60, 42));
		}
	}

	private void syncEditPresetCombo()
	{
		List<OverlayPreset> all = plugin.getPresetsSnapshot();
		OverlayPreset current = resolveEditingPreset();
		suppressComboEvents = true;
		try
		{
			editPresetCombo.removeAllItems();
			for (OverlayPreset p : all)
			{
				editPresetCombo.addItem(p);
			}
			if (current != null)
			{
				editPresetCombo.setSelectedItem(current);
				if (!renameField.hasFocus())
				{
					renameField.setText(current.getName());
				}
			}
		}
		finally
		{
			suppressComboEvents = false;
		}
	}

	private OverlayPreset resolveEditingPreset()
	{
		OverlayPreset p = plugin.findPresetById(editingPresetId);
		if (p != null)
		{
			return p;
		}
		OverlayPreset active = plugin.getActivePreset();
		if (active != null)
		{
			editingPresetId = active.getId();
			return active;
		}
		List<OverlayPreset> all = plugin.getPresetsSnapshot();
		if (!all.isEmpty())
		{
			editingPresetId = all.get(0).getId();
			return all.get(0);
		}
		return null;
	}

	private void rebuildPresetsBody()
	{
		presetsCardsPanel.removeAll();
		String activeId = plugin.getActivePresetId();
		List<OverlayPreset> all = plugin.getPresetsSnapshot();

		for (OverlayPreset preset : all)
		{
			boolean isActive = preset.getId().equals(activeId);
			presetsCardsPanel.add(buildPresetCard(preset, isActive));
			presetsCardsPanel.add(Box.createVerticalStrut(6));
		}

		presetsCardsPanel.revalidate();
		presetsCardsPanel.repaint();
	}

	private JPanel buildPresetCard(OverlayPreset preset, boolean isActive)
	{
		JPanel card = makeCardPanel(isActive ? GOLD : BORDER_MUTED);

		JPanel topRow = new JPanel(new BorderLayout(6, 0));
		topRow.setOpaque(false);
		topRow.setAlignmentX(Component.LEFT_ALIGNMENT);

		JLabel nameLbl = new JLabel(clip(preset.getName(), 20));
		nameLbl.setFont(FontManager.getRunescapeBoldFont());
		nameLbl.setForeground(isActive ? GOLD : Color.WHITE);
		nameLbl.setToolTipText(preset.getName());

		JLabel catChip = makeTagChip(preset.getCategory(), CARD_ALT_BG, isActive ? GOLD : TEXT_MUTED);

		topRow.add(nameLbl, BorderLayout.CENTER);
		topRow.add(catChip, BorderLayout.EAST);
		card.add(topRow);
		card.add(Box.createVerticalStrut(4));

		JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
		chips.setOpaque(false);
		chips.setAlignmentX(Component.LEFT_ALIGNMENT);

		chips.add(makeTagChip(preset.countEnabledRules() + " On", new Color(32, 58, 42), GOOD));
		chips.add(makeTagChip(preset.countDisabledRules() + " Off", new Color(68, 34, 34), WARN));
		if (preset.isPositionsCaptured())
		{
			String posLabel = preset.hasSavedOverlayPositions()
				? "Pos (" + preset.getOverlayPositions().size() + ")"
				: "Default Pos";
			chips.add(makeTagChip(posLabel, new Color(28, 52, 72), SKY));
		}
		if (preset.getAutoTrigger() != ActivityTrigger.MANUAL_ONLY)
		{
			chips.add(makeTagChip(shortTrigger(preset.getAutoTrigger()), new Color(62, 50, 26), AMBER));
		}
		card.add(chips);

		if (!preset.getDescription().isEmpty())
		{
			card.add(Box.createVerticalStrut(3));
			card.add(makeWrappingText(preset.getDescription(), TEXT_MUTED));
		}

		card.add(Box.createVerticalStrut(6));
		JPanel btnRow = new JPanel(new GridLayout(1, 3, 4, 0));
		btnRow.setOpaque(false);
		btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);

		JButton applyBtn = makePillButton(
			isActive ? "Re-apply" : "Apply",
			isActive ? new Color(34, 68, 46) : new Color(34, 58, 78),
			isActive ? GOOD : SKY,
			4
		);
		applyBtn.setToolTipText(isActive ? "Re-apply this preset (syncs any edited rules or positions)" : "Apply this preset");
		applyBtn.addActionListener(e -> plugin.applyPreset(preset.getId(), true, this::showToast));

		JButton savePosBtn = makePillButton("Save Pos", CARD_ALT_BG, GOLD, 4);
		savePosBtn.setToolTipText("Capture your current RuneLite overlay screen positions into this preset");
		savePosBtn.addActionListener(e -> {
			int count = plugin.captureOverlayPositionsForPreset(preset.getId());
			if (count == 0)
			{
				showToast("Saved default layout (Alt+Drag overlays for custom pos)");
			}
			else
			{
				showToast("Saved " + count + " layout keys to " + preset.getName());
			}
		});

		JButton editBtn = makePillButton("Edit", CARD_ALT_BG, Color.LIGHT_GRAY, 4);
		editBtn.addActionListener(e -> {
			editingPresetId = preset.getId();
			switchTab(1, true);
		});

		btnRow.add(applyBtn);
		btnRow.add(savePosBtn);
		btnRow.add(editBtn);
		card.add(btnRow);

		return card;
	}

	private JPanel buildCreateAndResetCard()
	{
		JPanel card = makeCardPanel(BORDER_MUTED);

		JLabel title = new JLabel("Custom Preset");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		title.setAlignmentX(Component.LEFT_ALIGNMENT);
		card.add(title);
		card.add(Box.createVerticalStrut(5));

		JPanel addRow = new JPanel(new BorderLayout(4, 0));
		addRow.setOpaque(false);
		addRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		addRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		addRow.add(newPresetNameField, BorderLayout.CENTER);

		JButton addBtn = makePillButton("+ Create", new Color(34, 58, 78), SKY, 3);
		addBtn.addActionListener(e -> {
			String name = newPresetNameField.getText().trim();
			if (name.isEmpty())
			{
				name = "Custom " + (plugin.getPresetsSnapshot().size() + 1);
			}
			OverlayPreset created = plugin.createCustomPreset(name, true);
			newPresetNameField.setText("");
			editingPresetId = created.getId();
			showToast("Created \"" + created.getName() + "\" with current positions");
			switchTab(1, true);
		});
		addRow.add(addBtn, BorderLayout.EAST);
		card.add(addRow);
		card.add(Box.createVerticalStrut(6));

		JPanel utilRow = new JPanel(new GridLayout(1, 2, 5, 0));
		utilRow.setOpaque(false);
		utilRow.setAlignmentX(Component.LEFT_ALIGNMENT);

		JButton minimalBtn = makePillButton("Toggle Minimal", CARD_ALT_BG, AMBER, 4);
		minimalBtn.addActionListener(e -> plugin.toggleMinimalMode(this::showToast));

		JButton resetBtn = makePillButton("Reset Defaults", CARD_ALT_BG, TEXT_MUTED, 4);
		resetBtn.addActionListener(e -> {
			int confirm = JOptionPane.showConfirmDialog(
				this,
				"Restore the 6 default Activity Overlay Presets? Custom presets and saved positions will be cleared.",
				"Reset Overlay Presets",
				JOptionPane.YES_NO_OPTION
			);
			if (confirm == JOptionPane.YES_OPTION)
			{
				plugin.resetDefaultPresets();
				editingPresetId = null;
				showToast("Restored default presets");
			}
		});

		utilRow.add(minimalBtn);
		utilRow.add(resetBtn);
		card.add(utilRow);
		card.add(Box.createVerticalStrut(5));

		JButton saveBaselineBtn = makePillButton("Save Current as Original Baseline", CARD_ALT_BG, SKY, 4);
		saveBaselineBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
		saveBaselineBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
		saveBaselineBtn.setToolTipText("Update the Original Baseline snapshot to your current plugins and overlay positions");
		saveBaselineBtn.addActionListener(e -> plugin.updateOriginalBaseline(this::showToast));
		card.add(saveBaselineBtn);

		return card;
	}

	private void rebuildEditBody()
	{
		editBodyPanel.removeAll();
		OverlayPreset preset = resolveEditingPreset();
		if (preset == null)
		{
			return;
		}

		editBodyPanel.add(buildOverlayPositionsEditCard(preset));
		editBodyPanel.add(Box.createVerticalStrut(6));
		editBodyPanel.add(buildPluginRulesSection(preset));

		editBodyPanel.revalidate();
		editBodyPanel.repaint();
	}

	private JPanel buildOverlayPositionsEditCard(OverlayPreset preset)
	{
		JPanel card = makeCardPanel(BORDER_MUTED);

		JPanel hdr = new JPanel(new BorderLayout(6, 0));
		hdr.setOpaque(false);
		hdr.setAlignmentX(Component.LEFT_ALIGNMENT);

		JLabel title = new JLabel("Screen Positions");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);

		boolean applyPos = preset.isApplyOverlayPositions();
		JButton toggleApplyBtn = makePillButton(
			applyPos ? "Restore: On" : "Restore: Off",
			applyPos ? new Color(32, 60, 42) : CARD_ALT_BG,
			applyPos ? GOOD : TEXT_MUTED,
			2
		);
		toggleApplyBtn.addActionListener(e -> plugin.setApplyOverlayPositions(preset.getId(), !applyPos));

		hdr.add(title, BorderLayout.WEST);
		hdr.add(toggleApplyBtn, BorderLayout.EAST);
		card.add(hdr);
		card.add(Box.createVerticalStrut(4));

		String status;
		if (preset.hasSavedOverlayPositions())
		{
			status = preset.getOverlayPositions().size() + " RuneLite overlay position keys saved.";
		}
		else if (preset.isPositionsCaptured())
		{
			status = "Default overlay layout saved. Switching here resets custom Alt+Drag positions.";
		}
		else
		{
			status = "No positions saved yet. Arrange overlays with Alt+Drag, then click Capture Pos.";
		}
		card.add(makeWrappingText(status, preset.isPositionsCaptured() ? SKY : TEXT_MUTED));
		card.add(Box.createVerticalStrut(5));

		JPanel btnRow = new JPanel(new GridLayout(1, 2, 5, 0));
		btnRow.setOpaque(false);
		btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);

		JButton captureBtn = makePillButton("Capture Pos", new Color(34, 58, 78), SKY, 4);
		captureBtn.addActionListener(e -> {
			int count = plugin.captureOverlayPositionsForPreset(preset.getId());
			if (count == 0)
			{
				showToast("Saved default layout (Alt+Drag overlays for custom pos)");
			}
			else
			{
				showToast("Captured " + count + " layout keys");
			}
		});

		JButton clearBtn = makePillButton("Clear Pos", CARD_ALT_BG, preset.isPositionsCaptured() ? WARN : TEXT_MUTED, 4);
		clearBtn.setEnabled(preset.isPositionsCaptured());
		clearBtn.addActionListener(e -> {
			plugin.clearOverlayPositionsForPreset(preset.getId());
			showToast("Cleared saved positions");
		});

		btnRow.add(captureBtn);
		btnRow.add(clearBtn);
		card.add(btnRow);

		return card;
	}

	private JPanel buildPluginRulesSection(OverlayPreset preset)
	{
		JPanel card = makeCardPanel(BORDER_MUTED);

		JPanel hdr = new JPanel(new BorderLayout(6, 0));
		hdr.setOpaque(false);
		hdr.setAlignmentX(Component.LEFT_ALIGNMENT);

		JLabel title = new JLabel("Plugin Rules");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);

		JButton importBtn = makePillButton("Import Enabled", CARD_ALT_BG, GOLD, 2);
		importBtn.setToolTipText("Add all currently enabled manageable plugins as ON rules");
		importBtn.addActionListener(e -> {
			int added = plugin.importEnabledPluginsIntoPreset(preset.getId());
			showToast("Imported " + added + " enabled plugins");
		});

		hdr.add(title, BorderLayout.WEST);
		hdr.add(importBtn, BorderLayout.EAST);
		card.add(hdr);
		card.add(Box.createVerticalStrut(4));

		String query = pluginSearchField.getText() != null
			? pluginSearchField.getText().trim().toLowerCase(Locale.ROOT)
			: "";

		List<PluginInfo> allPlugins = plugin.listManageablePlugins();
		int shown = 0;

		for (PluginInfo info : allPlugins)
		{
			PluginToggleState rule = preset.getPluginState(info.getKey());
			if (!matchesPluginFilter(rule))
			{
				continue;
			}
			if (!query.isEmpty() && !info.getDisplayName().toLowerCase(Locale.ROOT).contains(query))
			{
				continue;
			}
			card.add(buildPluginRuleRow(preset, info, rule));
			card.add(Box.createVerticalStrut(3));
			shown++;
		}

		if (shown == 0)
		{
			card.add(makeWrappingText("No installed plugins match that filter.", TEXT_MUTED));
		}

		return card;
	}

	private boolean matchesPluginFilter(PluginToggleState state)
	{
		switch (activePluginFilter)
		{
			case MANAGED:
				return state != PluginToggleState.IGNORE;
			case ON_ONLY:
				return state == PluginToggleState.ON;
			case OFF_ONLY:
				return state == PluginToggleState.OFF;
			case ALL:
			default:
				return true;
		}
	}

	private JPanel buildPluginRuleRow(OverlayPreset preset, PluginInfo info, PluginToggleState state)
	{
		Color accent = state == PluginToggleState.ON ? GOOD : (state == PluginToggleState.OFF ? WARN : BORDER_MUTED);

		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setBackground(CARD_ALT_BG);
		row.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 3, 0, 0, accent),
			new EmptyBorder(3, 5, 3, 5)
		));
		row.setAlignmentX(Component.LEFT_ALIGNMENT);

		JPanel left = new JPanel();
		left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
		left.setOpaque(false);

		JLabel nameLbl = new JLabel(clip(info.getDisplayName(), 16));
		nameLbl.setFont(FontManager.getRunescapeSmallFont());
		nameLbl.setForeground(state == PluginToggleState.IGNORE ? Color.LIGHT_GRAY : Color.WHITE);
		nameLbl.setToolTipText(info.getDisplayName() + (info.getDescription().isEmpty() ? "" : " - " + info.getDescription()));

		JLabel liveLbl = new JLabel(info.isEnabled() ? "Running" : "Stopped");
		liveLbl.setFont(FontManager.getRunescapeSmallFont().deriveFont(10f));
		liveLbl.setForeground(info.isEnabled() ? GOOD : TEXT_MUTED);

		left.add(nameLbl);
		left.add(liveLbl);

		JPanel pills = new JPanel(new GridLayout(1, 3, 2, 0));
		pills.setOpaque(false);

		JButton onBtn = makePillButton("On",
			state == PluginToggleState.ON ? new Color(34, 72, 46) : CARD_BG,
			state == PluginToggleState.ON ? GOOD : TEXT_MUTED, 2);
		onBtn.addActionListener(e -> plugin.setPluginRule(preset.getId(), info.getKey(), PluginToggleState.ON));

		JButton offBtn = makePillButton("Off",
			state == PluginToggleState.OFF ? new Color(84, 34, 34) : CARD_BG,
			state == PluginToggleState.OFF ? WARN : TEXT_MUTED, 2);
		offBtn.addActionListener(e -> plugin.setPluginRule(preset.getId(), info.getKey(), PluginToggleState.OFF));

		JButton ignBtn = makePillButton("Ign",
			state == PluginToggleState.IGNORE ? TAB_ACTIVE : CARD_BG,
			state == PluginToggleState.IGNORE ? Color.WHITE : TEXT_MUTED, 2);
		ignBtn.addActionListener(e -> plugin.setPluginRule(preset.getId(), info.getKey(), PluginToggleState.IGNORE));

		pills.add(onBtn);
		pills.add(offBtn);
		pills.add(ignBtn);

		row.add(left, BorderLayout.CENTER);
		row.add(pills, BorderLayout.EAST);
		return row;
	}

	private void rebuildAutoBody()
	{
		autoBodyPanel.removeAll();
		autoBodyPanel.add(buildAutoControlCard());
		autoBodyPanel.add(Box.createVerticalStrut(6));

		liveContextCardHolder.setOpaque(false);
		liveContextCardHolder.setAlignmentX(Component.LEFT_ALIGNMENT);
		updateLiveContextCard();
		autoBodyPanel.add(liveContextCardHolder);
		autoBodyPanel.add(Box.createVerticalStrut(6));

		autoBodyPanel.add(buildTriggerBindingsCard());
		autoBodyPanel.revalidate();
		autoBodyPanel.repaint();
	}

	private JPanel buildAutoControlCard()
	{
		boolean enabled = config.enableAutoSwitch();
		boolean paused = plugin.isAutoSwitchPaused();
		Color border = !enabled ? BORDER_MUTED : (paused ? AMBER : new Color(56, 114, 74));

		JPanel card = makeCardPanel(border);

		JPanel hdr = new JPanel(new BorderLayout(6, 0));
		hdr.setOpaque(false);
		hdr.setAlignmentX(Component.LEFT_ALIGNMENT);

		JLabel title = new JLabel("Auto-Switch");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);

		JLabel stateLbl = new JLabel(!enabled ? "Disabled" : (paused ? "Paused" : "Active"));
		stateLbl.setFont(FontManager.getRunescapeSmallFont());
		stateLbl.setForeground(!enabled ? TEXT_MUTED : (paused ? AMBER : GOOD));

		hdr.add(title, BorderLayout.WEST);
		hdr.add(stateLbl, BorderLayout.EAST);
		card.add(hdr);
		card.add(Box.createVerticalStrut(4));

		card.add(makeWrappingText(
			"Priority: Wilderness > Boss/Raid > Slayer > Bank/GE > Clue > Skilling. Delay: "
				+ config.autoSwitchDebounceTicks() + " ticks.",
			TEXT_MUTED));
		card.add(Box.createVerticalStrut(6));

		JPanel btnRow = new JPanel(new GridLayout(1, enabled ? 2 : 1, 5, 0));
		btnRow.setOpaque(false);
		btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);

		JButton masterBtn = makePillButton(
			enabled ? "Disable Auto" : "Enable Auto-Switch",
			enabled ? new Color(68, 36, 36) : new Color(34, 68, 46),
			enabled ? WARN : GOOD,
			4
		);
		masterBtn.addActionListener(e -> {
			plugin.toggleAutoSwitchEnabled();
			showToast(enabled ? "Auto-Switch disabled" : "Auto-Switch enabled");
		});
		btnRow.add(masterBtn);

		if (enabled)
		{
			JButton pauseBtn = makePillButton(
				paused ? "Resume" : "Pause",
				paused ? new Color(34, 68, 46) : new Color(68, 52, 26),
				paused ? GOOD : AMBER,
				4
			);
			pauseBtn.addActionListener(e -> {
				plugin.setAutoSwitchPaused(!paused);
				showToast(paused ? "Auto-Switch resumed" : "Auto-Switch paused");
			});
			btnRow.add(pauseBtn);
		}

		card.add(btnRow);
		return card;
	}

	private void updateLiveContextCard()
	{
		liveContextCardHolder.removeAll();
		ContextSnapshot ctx = plugin.getLiveContext();

		JPanel card = makeCardPanel(BORDER_MUTED);
		JLabel title = new JLabel("Live Detected Context");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		title.setAlignmentX(Component.LEFT_ALIGNMENT);
		card.add(title);
		card.add(Box.createVerticalStrut(5));

		if (!ctx.isLoggedIn())
		{
			card.add(makeWrappingText("Log in to inspect live region and activity triggers.", TEXT_MUTED));
		}
		else
		{
			ActivityTrigger primary = ActivityContextDetector.primaryTrigger(ctx);
			JPanel grid = new JPanel(new GridLayout(0, 2, 6, 3));
			grid.setOpaque(false);
			grid.setAlignmentX(Component.LEFT_ALIGNMENT);

			addMetaCell(grid, "Primary", shortTrigger(primary), GOLD);
			addMetaCell(grid, "Region ID", Integer.toString(ctx.getRegionId()), SKY);
			addMetaCell(grid, "Wilderness", ctx.isInWilderness() ? "Yes" : "No", ctx.isInWilderness() ? WARN : TEXT_MUTED);
			addMetaCell(grid, "Boss / Raid", (ctx.isInRaid() || ActivityContextDetector.isBossRegion(ctx.getRegionId())) ? "Yes" : "No",
				(ctx.isInRaid() || ActivityContextDetector.isBossRegion(ctx.getRegionId())) ? GOOD : TEXT_MUTED);
			addMetaCell(grid, "Slayer Task", ctx.isOnSlayerTask() ? "Active" : "None", ctx.isOnSlayerTask() ? GOOD : TEXT_MUTED);
			addMetaCell(grid, "Bank / GE", (ctx.isBankOpen() || ActivityContextDetector.isBankHubRegion(ctx.getRegionId())) ? "Yes" : "No",
				(ctx.isBankOpen() || ActivityContextDetector.isBankHubRegion(ctx.getRegionId())) ? SKY : TEXT_MUTED);
			addMetaCell(grid, "Clue Scroll", ctx.isHasClueScroll() ? "In Inv" : "No", ctx.isHasClueScroll() ? AMBER : TEXT_MUTED);
			addMetaCell(grid, "In Combat", ctx.isInCombat() ? "Yes" : "No", ctx.isInCombat() ? GOOD : TEXT_MUTED);
			card.add(grid);
		}

		liveContextCardHolder.add(card, BorderLayout.CENTER);
		liveContextCardHolder.revalidate();
		liveContextCardHolder.repaint();
	}

	private JPanel buildTriggerBindingsCard()
	{
		JPanel card = makeCardPanel(BORDER_MUTED);

		JLabel title = new JLabel("Preset Triggers");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		title.setAlignmentX(Component.LEFT_ALIGNMENT);
		card.add(title);
		card.add(Box.createVerticalStrut(5));

		for (OverlayPreset preset : plugin.getPresetsSnapshot())
		{
			JPanel row = new JPanel();
			row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
			row.setBackground(CARD_ALT_BG);
			row.setBorder(new EmptyBorder(5, 6, 5, 6));
			row.setAlignmentX(Component.LEFT_ALIGNMENT);

			JLabel nameLbl = new JLabel(preset.getName());
			nameLbl.setFont(FontManager.getRunescapeSmallFont());
			nameLbl.setForeground(Color.WHITE);
			nameLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

			JComboBox<ActivityTrigger> triggerCombo = new JComboBox<>(ActivityTrigger.values());
			triggerCombo.setSelectedItem(preset.getAutoTrigger());
			triggerCombo.setBackground(CARD_BG);
			triggerCombo.setForeground(Color.WHITE);
			triggerCombo.setFont(FontManager.getRunescapeSmallFont());
			triggerCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
			triggerCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
			triggerCombo.addActionListener(e -> {
				ActivityTrigger picked = (ActivityTrigger) triggerCombo.getSelectedItem();
				if (picked != null && picked != preset.getAutoTrigger())
				{
					plugin.setAutoTriggerForPreset(preset.getId(), picked);
					showToast(preset.getName() + " -> " + shortTrigger(picked));
				}
			});

			row.add(nameLbl);
			row.add(Box.createVerticalStrut(3));
			row.add(triggerCombo);
			card.add(row);
			card.add(Box.createVerticalStrut(4));
		}

		return card;
	}

	private void showToast(String message)
	{
		if (disposed || message == null)
		{
			return;
		}
		activeToastText = message;
		toastExpiresAtMs = System.currentTimeMillis() + 3500L;
		statusBarLabel.setText(clip(message, 31));
		statusBarLabel.setToolTipText(message);
		toastClearTimer.restart();
	}

	private static String shortTrigger(ActivityTrigger t)
	{
		if (t == null)
		{
			return "Manual";
		}
		switch (t)
		{
			case WILDERNESS:
				return "Wilderness";
			case BOSS_OR_RAID:
				return "Boss / Raid";
			case ON_SLAYER_TASK:
				return "Slayer";
			case AT_BANK_OR_GE:
				return "Bank / GE";
			case HAS_CLUE_SCROLL:
				return "Clue";
			case SKILLING_IDLE:
				return "Skilling";
			case MANUAL_ONLY:
			default:
				return "Manual";
		}
	}

	private static JScrollPane wrapScroll(JPanel body)
	{
		JPanel container = new ViewportWidthPanel();
		container.setLayout(new BorderLayout());
		container.setBackground(ColorScheme.DARK_GRAY_COLOR);
		body.setBorder(new EmptyBorder(4, 8, 10, 8));
		container.add(body, BorderLayout.NORTH);

		JScrollPane scroll = new JScrollPane(container);
		scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(null);
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		scroll.getViewport().setBackground(ColorScheme.DARK_GRAY_COLOR);
		return scroll;
	}

	private static JPanel makeCardPanel(Color borderColor)
	{
		JPanel card = new JPanel();
		card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
		card.setBackground(CARD_BG);
		card.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(borderColor),
			new EmptyBorder(7, 8, 7, 8)
		));
		card.setAlignmentX(Component.LEFT_ALIGNMENT);
		return card;
	}

	private static void addMetaCell(JPanel grid, String label, String value, Color valueColor)
	{
		JPanel cell = new JPanel();
		cell.setLayout(new BoxLayout(cell, BoxLayout.Y_AXIS));
		cell.setOpaque(false);

		JLabel k = new JLabel(label);
		k.setFont(FontManager.getRunescapeSmallFont());
		k.setForeground(TEXT_MUTED);

		JLabel v = new JLabel(clip(value, 16));
		v.setFont(FontManager.getRunescapeSmallFont());
		v.setForeground(valueColor);
		v.setToolTipText(value);

		cell.add(k);
		cell.add(v);
		grid.add(cell);
	}

	private static JTextArea makeWrappingText(String text, Color color)
	{
		JTextArea area = new JTextArea(text);
		area.setEditable(false);
		area.setFocusable(false);
		area.setOpaque(false);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setFont(FontManager.getRunescapeSmallFont());
		area.setForeground(color);
		area.setBorder(null);
		area.setAlignmentX(Component.LEFT_ALIGNMENT);
		return area;
	}

	private static JLabel makeTagChip(String text, Color bg, Color fg)
	{
		JLabel lbl = new JLabel(text);
		lbl.setFont(FontManager.getRunescapeSmallFont().deriveFont(Font.PLAIN, 11f));
		lbl.setOpaque(true);
		lbl.setBackground(bg);
		lbl.setForeground(fg);
		lbl.setBorder(new EmptyBorder(1, 5, 1, 5));
		return lbl;
	}

	private static JButton makePillButton(String text, Color bg, Color fg, int vPad)
	{
		JButton btn = new JButton(text);
		btn.setFont(FontManager.getRunescapeSmallFont());
		btn.setForeground(fg);
		btn.setBackground(bg);
		btn.setOpaque(true);
		btn.setFocusPainted(false);
		btn.setContentAreaFilled(true);
		btn.setHorizontalAlignment(SwingConstants.CENTER);
		btn.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(BORDER_MUTED),
			new EmptyBorder(vPad, 5, vPad, 5)
		));
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return btn;
	}

	private static void styleTextField(JTextField field, String tooltip)
	{
		field.setBackground(CARD_BG);
		field.setForeground(Color.WHITE);
		field.setCaretColor(Color.WHITE);
		field.setFont(FontManager.getRunescapeSmallFont());
		field.setToolTipText(tooltip);
		field.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(BORDER_MUTED),
			new EmptyBorder(3, 6, 3, 6)
		));
	}

	private static String clip(String s, int maxLen)
	{
		if (s == null)
		{
			return "";
		}
		return s.length() > maxLen ? s.substring(0, maxLen - 2) + ".." : s;
	}

	private static final class PlaceholderTextField extends JTextField
	{
		private final String placeholder;

		PlaceholderTextField(String placeholder)
		{
			this.placeholder = placeholder;
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			super.paintComponent(g);
			if (getText().isEmpty() && placeholder != null && !placeholder.isEmpty())
			{
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
				g2.setColor(TEXT_MUTED);
				g2.setFont(getFont());
				Insets ins = getInsets();
				FontMetrics fm = g2.getFontMetrics();
				int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
				g2.drawString(placeholder, ins.left + 1, y);
				g2.dispose();
			}
		}
	}

	private static final class SimpleDocListener implements DocumentListener
	{
		private final Runnable onChange;

		SimpleDocListener(Runnable onChange)
		{
			this.onChange = onChange;
		}

		@Override
		public void insertUpdate(DocumentEvent e)
		{
			onChange.run();
		}

		@Override
		public void removeUpdate(DocumentEvent e)
		{
			onChange.run();
		}

		@Override
		public void changedUpdate(DocumentEvent e)
		{
			onChange.run();
		}
	}

	private static final class ViewportWidthPanel extends JPanel implements Scrollable
	{
		ViewportWidthPanel()
		{
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setBackground(ColorScheme.DARK_GRAY_COLOR);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return 48;
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}
}
