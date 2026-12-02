# Activity Overlay Presets

Switch HUD overlay screen layouts and plugin sets in one click as you move between Old School RuneScape activities (Bossing & Raids, Slayer, Skilling & AFK, Clue Scrolls, Wilderness / PvP, Clean / Minimal, or custom presets).

## Features

- Tri-state plugin rules (`On` / `Off` / `Ignore`) per preset. Unconfigured plugins stay on `Ignore`, core rendering/system plugins (GPU, 117 HD, Stretched Mode, Bank, Config, and this plugin itself) are protected, and active plugin conflicts are checked before enabling any plugin.
- RuneLite overlay screen position capture and restore (`_preferredLocation`, `_preferredPosition`, `_preferredSize`, `_origin`, `_originX`, `_originY`, `snapcorner_*`). Arrange overlays with `Alt+Drag`, click Save Pos, and restore those positions automatically on preset switch. Resetting `snapcorner_*` keys takes full effect after a RuneLite restart.
- One-click Revert / Undo saves a rollback snapshot of changed plugins and overlay positions so you can undo from the sidebar, hotkey, or HUD pill.
- Six starter activity presets (Bossing & Raids, Slayer, Skilling & AFK, Clue Scrolls, Wilderness / PvP, Clean / Minimal) plus custom presets you can create, clone, rename, customize, or reset at any time.
- Optional auto-switch with configurable tick debounce based on Wilderness, Raid/Boss regions, Active Slayer Task, Bank/GE, Clue Scrolls in inventory, or Skilling/Free Roam, with automatic pause on manual preset switches.
- Hotkeys to cycle presets, toggle Clean/Minimal mode, revert, or jump directly to presets #1-#3, plus an optional HUD pill with a right-click quick-switch and Revert menu.

## Compliance

Activity Overlay Presets is strictly a UI and client layout helper. It never automates gameplay input, alters game state, modifies game menu entries, or performs external network requests.

## License

BSD 2-Clause License. Copyright (c) 2026, Daniel Cook.
