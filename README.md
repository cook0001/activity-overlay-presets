# Activity Overlay Presets

Switch HUD overlay screen layouts and plugin sets in one click as you move between Old School RuneScape activities (Bossing & Raids, Slayer, Skilling & AFK, Clue Scrolls, Wilderness / PvP, Clean / Minimal, or custom presets).

## Features

- **Tri-State Plugin Rules (`On` / `Off` / `Ignore`):** Configure any installed core or Plugin Hub plugin per preset. Unconfigured plugins stay on `Ignore`, and core rendering/system plugins (GPU, 117 HD, Stretched Mode, Bank, Config, and this plugin itself) are protected so switching presets never breaks your client. Active plugin conflicts are checked before enabling any plugin.
- **RuneLite Overlay Screen Position Capture & Restore:** Arrange your RuneLite overlays with `Alt+Drag` for an activity, click **Save Pos**, and restore those exact overlay coordinates, anchors, sizes, and snap corners automatically whenever you switch presets. Only RuneLite overlay placement keys (`_preferredLocation`, `_preferredPosition`, `_preferredSize`, `_origin`, `_originX`, `_originY`, `snapcorner_*`) are touched.
- **1-Click Revert / Undo:** Every preset switch saves a rollback snapshot of the exact plugins and overlay positions changed so you can undo immediately from the sidebar, hotkey, or HUD pill.
- **6 Starter Activity Presets + Custom Presets:** Ships with **Bossing & Raids**, **Slayer**, **Skilling & AFK**, **Clue Scrolls**, **Wilderness / PvP**, and **Clean / Minimal** presets. Create, clone, rename, customize, or reset presets at any time.
- **Optional Auto-Switch with Debounce & Manual Pause:** Opt in to automatic switching based on Wilderness, Raid/Boss regions, Active Slayer Task, Bank/GE, Clue Scrolls in inventory, or Skilling/Free Roam. Includes configurable tick delay and automatic pause whenever you manually pick a preset.
- **Hotkeys & Compact HUD Pill:** Bind hotkeys to cycle presets, toggle Clean/Minimal mode, revert, or jump directly to presets #1–#3. The optional on-screen HUD pill shows your active preset and provides a right-click quick-switch & Revert menu.

## Compliance

Activity Overlay Presets is strictly a UI and client layout helper. It never automates gameplay input, alters game state, modifies game menu entries, or performs external network requests.

## License

BSD 2-Clause License. Copyright (c) 2026, Daniel Cook.
