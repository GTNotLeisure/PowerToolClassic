# PowerTool Classic

English | [简体中文](README_zh.md)

An unofficial Minecraft 1.7.10 / GT New Horizons port of TeaCon's [PowerTool](https://github.com/teaconmc/PowerTool), adding in-world holographic signs, NEI recipe displays, machine status displays, and Examine Holo Glass.

## Features & Usage

### Holographic Signs

Project floating text into the world. The placer (or an operator) right-clicks a sign to open its editor.

- **Holographic Sign**: Multi-line floating text with `&` color codes (e.g. `&eyellow &lbold`) and auto-refreshing placeholders:
  - `{online}` — current online player count
  - `{player}` — name of the player viewing the sign
  - `{score:player:objective}` — scoreboard value (use `*` as the player for the highest score)
  - Supports alignment, shadow, background, glow, double-sided rendering, and direction lock.
- **Hyperlink Holographic Sign**: Displays a line of text. Other players can right-click to open an `http://` or `https://` link in their browser (with a confirmation prompt).
- **JSON Holographic Sign**: One vanilla JSON text component per line (same syntax as `/tellraw`), supporting `hoverEvent` (shown below the sign when looking at it) and `clickEvent`. `run_command` runs with the clicking player's permissions and is restricted by default to signs last edited by an operator (configurable).
- **Triggering your own sign**: Sneak + right-click while floating (when mounted on a face, sneak + right-click opens the editor instead).

### Recipe Display

Projects an NEI recipe into the world using NEI's bookmark preview layout (requires NEI).

1. Place the display and right-click to open its screen.
2. Bookmark the target recipe in NEI while the screen (or a recipe page opened from it) is open.
3. The display automatically updates to the most recently bookmarked recipe.

- Hover over an item on the display to see its tooltip.
- **Right-click** an item to look up its recipes in NEI, or **sneak + right-click** for its uses (both tooltips and click lookup can be toggled off in settings).
- If a recipe is later removed or changed and cannot be loaded, the display falls back to showing its saved output with a missing-recipe notice.

### Machine Status Display

Projects a machine's live Waila status into the world (without Waila, displays the machine's name and coordinates).

- **Mount & bind (fastest)**: Hold the display and **sneak + right-click** a machine to mount onto that face and bind automatically. Moving the machine together with its mounted display via a Matter Manipulator preserves the binding.
- **Rebind**: Open the display's screen, click **Rebind**, then sneak + right-click the target machine within 30 seconds.
- **By coordinates**: Enter X, Y, and Z directly in the screen (operators only by default, as this bypasses claim protection).
- Toggle icon, name, details, mod name, and advanced info individually. Target machines must be in the same dimension and within 32 blocks (configurable).

### Face Mounting

All three display types can be mounted flush onto any block face like a cover:

- **How to mount**: Hold the display and **sneak + right-click** a block face, or switch **Mount** to **Face** in an existing display's settings and pick a side.
- **Behavior**: Renders as a flat, collision-free plate with 90° rotation steps (scale, offset, follow-player, and double-sided are disabled). Breaking the block behind leaves the plate in place.
- **Interaction**: A **plain right-click** passes through to the block behind (so machines still open normally; if the block has no GUI, the display's settings open). **Sneak + right-click with an empty hand** always opens the display's settings. For mounted hyperlink/JSON signs on blocks with a GUI, other players sneak + right-click to trigger the link or click event.

### Examine Holo Glass

Highlights selected block types through walls while held or worn in the helmet slot, making hidden display blocks easy to locate.

- **Right-click**: Open the menu to toggle block groups (PowerTool Classic blocks, invisible blocks, command blocks, mob spawners).
- **Sneak + right-click**: Equip directly in the helmet slot.

## Permissions & Configuration

- By default, only the player who placed a display and operators can edit it (`placerCanEdit` in `config/powertoolclassic.cfg`).
- Configuration options also cover crafting recipe toggles, JSON sign command restrictions, machine binding distance and GregTech owner checks, and per-display scale/offset limits.
- Settings can also be changed in game: select the mod in the mod list and click Config. Most settings take effect as soon as you click Done.
- The view distance (`general.viewDistance`, default 64 blocks) applies to every sign and display alike: normal-size and smaller ones disappear at 64 blocks, enlarged ones and large wall screens reach up to twice as far, and the distance a panel is offset from its block is added on top. Item display tooltips use `item_display.tooltipDistance` (default 24 blocks) with the same rule.
- The sharp distance (`general.sharpDistance`, default 16 blocks) keeps display pictures fully sharp within that range and smooths them further away to avoid flicker.

### Upgrading from 0.1.2

- The sign config category was renamed from `signs` to `holographic_sign`, and `placeholderInterval` to `placeholderRefreshTicks`. Old config files are migrated on startup and keep their values.
- The separate `viewDistance` settings of recipe displays, machine status displays and item displays were merged into `general.viewDistance`; their old values are not carried over. Server owners who changed them should set the new one after updating.

## Dependencies

- **Required**: Minecraft 1.7.10 (Forge), [ModularUI2](https://github.com/GTNewHorizons/ModularUI2), [GTNHLib](https://github.com/GTNewHorizons/GTNHLib)
- **Optional integrations**:
  - [NotEnoughItems (GTNH)](https://github.com/GTNewHorizons/NotEnoughItems) — required for Recipe Display
  - [Waila (GTNH)](https://github.com/GTNewHorizons/waila) — detailed info on Machine Status Display
  - [GuideNH](https://github.com/GTNewHorizons/GuideNH) — built-in in-game guidebook (English & Chinese)
  - [GregTech 5 Unofficial](https://github.com/GTNewHorizons/GT5-Unofficial) — optional machine owner verification

## Building

```bash
./gradlew build
./gradlew test
```

## Credits and License

PowerTool Classic is an unofficial 1.7.10 port, adapted from [PowerTool](https://github.com/teaconmc/PowerTool) by TeaCon (IzzelAliz, 3TUSK, xkball), which is licensed under GPL-3.0. The holographic sign and recipe display features are ported from PowerTool's Minecraft 26.1 NeoForge sources and modified for Minecraft 1.7.10 starting 2026-12-08.

- The recipe display block texture (`textures/blocks/recipe_display.png`) is PowerTool's `jei_recipe_display_block.png` by xkball, used unchanged under GPL-3.0.
- The holographic sign textures (`textures/blocks/holographic_sign.png`, `holographic_hyperlink.png`, and `holographic_json.png`) are PowerTool's item textures of the same names (added to PowerTool by Zoshsgahdnkc and MalayP), used unchanged under GPL-3.0. Parts of the holographic sign code in PowerTool come from [GlowCase](https://github.com/ModFest/glowcase) by the ModFest team (CC0-1.0); the ported files keep that notice.
- The Examine Holo Glass item texture (`textures/items/examine_holo_glass.png`) is PowerTool's item texture of the same name (added to PowerTool by MalayP), used unchanged under GPL-3.0. The Examine Holo Glass item, screen, and outline rendering are ported from PowerTool code by xkball.

PowerTool Classic is distributed under the GNU General Public License v3.0. See [LICENSE](LICENSE).