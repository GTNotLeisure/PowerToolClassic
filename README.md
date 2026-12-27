# PowerTool Classic

![PowerTool Classic banner: in-world holographic displays for Minecraft 1.7.10 / GTNH. An in-game scene shows an Electric Blast Furnace with a floating sign, a recipe display, and the item, machine status and image displays.](docs/images/banner_en.png)

English | [简体中文](README_zh.md)

**PowerTool Classic** is an unofficial Minecraft 1.7.10 / GT New Horizons (GTNH) port of TeaCon's [PowerTool](https://github.com/teaconmc/PowerTool). It adds in-world holographic displays for floating text, NEI recipes, live machine status, items, and images, along with Examine Holo Glass for locating hidden display blocks.

## Overview

| Block / Item | Purpose |
| --- | --- |
| **Holographic Signs** (Plain / Hyperlink / JSON) | Project floating text, clickable web links, or interactive JSON text into the world |
| **Recipe Display** | Project an NEI recipe in-world with item tooltips and quick recipe/usage lookups |
| **Machine Status Display** | Show live Waila information or GregTech Scanner readouts for a bound machine |
| **Item Display** | Display an item as a 2D icon or 3D model, optionally with its full tooltip always visible |
| **Image Display** | Show local or web PNG, JPG, and animated GIF images to everyone on the server |
| **Examine Holo Glass** | Highlight hidden holographic blocks, invisible blocks, command blocks, and spawners through walls |

![A silicon production line with a title sign, a flow chart, a recipe panel, two machine status panels, and a floating silicon ingot](docs/images/overview_en.png)

*A silicon line set up with a sign, image, recipe, machine status, and item displays. **Base** and **Beam** are turned on here; both are off by default.*

---

## Features & Usage

![Three empty displays showing a gem, a gear with text lines, and a picture frame above their bases](docs/images/display_icons_en.png)

*Displays with nothing set yet show an icon of their type: item, machine status, and image.*

**Base & beam**: Floating item, machine status, and image displays show their base and an icon while they are empty. Once content is set, only the content is shown by default. To keep the base, turn on **Base** in the settings; with the base on, you can also turn on **Beam**, a light that rises from the base to the content. The two have separate switches, but the beam only shows together with the base. Mounted displays show neither.

![Three identical machine block models floating and spinning in step: one alone, one above a base, and one above a base with a beam of light](docs/images/base_and_beam.gif)

*Left to right: content only (default), base only, and base with beam.*

**Direction**: In the settings, floating displays and holographic signs can be set to **Follow** the player or stay **Locked**. When following, the content turns to face each player separately. When locked, you can set the rotation yourself and turn on double-sided display. Recipe displays are locked by default; all others follow the player. Mounted displays do not follow, and a 3D model that floats and spins turns on its own instead of facing the player.

![Two image displays with a smiley face, seen while walking around them: the left one keeps facing the viewer, the right one stays still](docs/images/follow_player.gif)

*Left: following the player. Right: locked. As you walk around them, only the left one keeps facing you.*

### Holographic Signs

Project floating text anywhere in the world. By default, the player who placed a sign, their GregTech teammates, and server operators can right-click it to open the editor.

![Holographic signs above a chest and furnace, a beacon, and bookshelves](docs/images/signs_en.png)

*Left to right: a plain sign with a live player count, a JSON sign that teleports on click, and a hyperlink sign.*

![The sign editor open next to the sign being edited](docs/images/sign_editor_en.png)

*The editor for a plain sign with many [placeholders](#sign-placeholders), and the sign itself on the right.*

- **Plain Holographic Sign**
  - Multi-line floating text with `&` formatting and color codes (e.g., `&eyellow &lbold`).
  - Auto-refreshing [placeholders](#sign-placeholders) such as `{online}`, `{tps}` and `{redstone:Running:Stopped}`.
  - Configurable alignment, text shadow, background plate, glow, double-sided rendering, and direction lock.
- **Hyperlink Holographic Sign**
  - Displays a custom line of text, with placeholders. When another player right-clicks it, a confirmation prompt appears before opening the `http://` or `https://` link in their browser.
- **JSON Holographic Sign**
  - Accepts one vanilla JSON text component per line (same syntax as `/tellraw`).
  - Supports `hoverEvent` (displayed below the sign while looking at it) and `clickEvent`.
  - `run_command` always executes with the clicking player's own permissions. For safety, click commands only run on signs whose content was last changed by an operator by default (configurable). An operator opening a sign or changing its style does not approve its commands, and any later change by another player takes the approval back.
- **Animated Text Effects** *(optional: GTNLLib)*
  - Plain and JSON signs support GTNLLib's animated text markup using `&{effect}` before the text and `&r` to end the effect.
  - Examples: `&{er}Rainbow` (exotic rainbow), `&{ba}Gold` (burnished auric), `&{ba;#fc0;2}Fast gold` (custom color, double speed).
  - Effects animate within `holographic_sign.textEffectDistance` (default 32 blocks). Beyond that distance—or if GTNLLib is not installed—the markup is hidden and the text renders normally.
  - Note: There is no effect named `rainbow`; see GTNLLib's `TEXT_EFFECTS.md` for the full list of effect names and parameters.
- **Testing your own sign**
  - While floating, **sneak + right-click** triggers your own hyperlink or click event. When mounted on a block face, sneak + right-click opens the editor instead.

#### Sign placeholders

All three signs fill these in. **Insert Placeholder...** in the editor lists them; click one to insert it. Names are case-sensitive.

| Placeholder | Shows |
| --- | --- |
| `{player}` | Name of the player viewing the sign |
| `{online}`, `{maxPlayers}` | Players online and player slots, e.g. `{online}/{maxPlayers}` shows `3/20` |
| `{score:player:objective}` | Scoreboard value (use `*` as the player name for the highest score) |
| `{worldTime}`, `{day}` | Time of day (`07:30`) and day number in the sign's dimension |
| `{time}`, `{date}` | Real time and date at the server |
| `{redstone}` | Redstone signal strength at the sign, 0–15 |
| `{redstone:Running:Stopped}` | First text with a redstone signal, second text without |
| `{lastSeen:player}` | How long ago the player was last online, e.g. `3d 4h ago`, or `Online` (ServerUtilities) |
| `{playtime:player}`, `{activeTime:player}` | Time played, with and without AFK time (ServerUtilities) |
| `{wirelessEU}` | EU in the GregTech wireless network of the player who placed the sign |
| `{pollution}` | GregTech pollution of the chunk |
| `{tps}`, `{mspt}` | Server ticks per second, and milliseconds per tick |
| `{uptime}` | How long the server has been running |
| `{restart}` | Time until the automatic restart (ServerUtilities) |

- `{redstone}` looks at the blocks around the sign, like a redstone lamp does.
- `{wirelessEU}` always shows the network of whoever placed the sign: their team's shared network, or their own if they have no team. Everyone who can see the sign can read it, and it cannot show another player's network.
- `{lastSeen}`, `{playtime}` and `{activeTime}` follow the ServerUtilities leaderboard permissions of whoever placed the sign. `{lastSeen}` counts the time the server was running. By default, AFK time starts after 5 minutes without input.
- A name the mod does not know stays as written, a wrong argument or an unknown player shows `?`, and a value that is not available (for example because the other mod is missing) shows `-`.
- Directly after `&`, braces are effect markup, so `&{time}` is not a placeholder.

---

### Recipe Display

Projects an NEI recipe into the world using NEI's bookmark preview layout *(requires NEI)*.

![A beacon crafting recipe and an Electric Blast Furnace recipe floating in the world](docs/images/recipe_display_en.png)

*A crafting recipe and a GregTech recipe. Looking at the hot silicon ingot shows its tooltip.*

**How to bind a recipe:**

1. Place the display and right-click it to open the settings screen.
2. Bookmark the desired recipe in NEI while that screen (or a recipe page opened from it) is open.
3. The display automatically updates to show the most recently bookmarked recipe.

**Interaction & fallback:**

- Look at any item on the display to see its tooltip.
- **Right-click** an item to look up its recipes in NEI, or **sneak + right-click** to check its uses (both tooltips and click lookups can be disabled in settings).
- If a recipe is later removed or changed and can no longer be loaded, the display falls back to showing the saved output item with a missing-recipe notice.

---

### Machine Status Display

Projects a machine's live **Waila** status or **GregTech Scanner** readout into the world (without Waila, it displays the machine's name and coordinates). The target machine must be in the same dimension and within 32 blocks (configurable).

![Two status panels on either side of a running Electric Blast Furnace](docs/images/machine_status_en.png)

*The same Electric Blast Furnace in **Waila** mode (left) and **Scanner** mode (right).*

**Binding a machine:**

- **Bind on placement**: **Right-click** a block to place the display floating and bind it automatically; **sneak + right-click** a block face to mount it flush and bind it at the same time.
- **Relocation support**: Moving a machine together with its mounted display using a Matter Manipulator preserves the binding.
- **Rebinding**: Open the display's settings, click **Rebind**, and **sneak + right-click** the new target machine within 30 seconds.
- **Coordinate input**: Enter X, Y, and Z directly in the settings screen (restricted to operators by default, as this bypasses claim protection).

**Display options:**

- Switch **Content** between **Waila** and **Scanner** modes. Scanner mode includes a **Hide common** toggle to filter out generic lines shared by every machine of that type.
- Individually toggle the icon, name, details, mod name, and advanced info.

---

### Item Display

Displays an item in the world, with the option to keep its full tooltip visible on screen.

![An enchanted diamond pickaxe with its tooltip, a machine block model bobbing up and down as it spins, and a diamond sword tooltip](docs/images/item_display_en.gif)

*Left to right: 2D icon with tooltip, 3D model floating up and down and spinning, and tooltip only.*

- **Setting the item**: Right-click the display while holding an item (the item is not consumed; only a copy is stored), or open the settings empty-handed and drag an item in from NEI.
- **Display modes**: **2D icon**, **3D model** (optionally floating and spinning like a dropped item), or **tooltip only**.
- **Tooltip options**:
  - Show the tooltip **always** or **only while looking** at the display, adjust its position independently, and optionally include advanced details (like `F3+H`).
  - Hold `Shift` while looking at the display to view the item's Shift details page.
  - If **ChromaticTooltips** is installed, the tooltip automatically uses its styling.
  - Tooltips have their own view distance setting (`item_display.tooltipDistance`, default 24 blocks).

---

### Image Display

Displays PNG, JPG, or animated GIF images from local files or the web to all players on the server.

![Two still pictures and a spinning pixel-art globe floating above the bases of their displays](docs/images/image_display.gif)

*Two still images and an animated GIF.*

- **Choosing an image**
  - Right-click the display to open its screen. Click **Open folder** to place image files in `powertoolclassic/images`, or enter a local file path or an `http://` / `https://` URL directly.
  - For web URLs, you can either **use as a link** (each viewer downloads it directly—note that the remote host will see viewers' IP addresses) or **upload a copy** to the server.
  - Before clicking **Upload**, the screen previews the processed dimensions, frame count, and estimated VRAM usage.
- **Automatic resizing & pixel art**
  - Images are automatically resized on the uploader's machine to stay within server limits (defaults: 2 MB max file size, 1024 px longest side for still images, 512 px longest side, 150 frames, and ~4 million total pixels for animations; excess frames are dropped evenly while preserving playback speed).
  - Integer-upscaled pixel art is automatically detected and restored to its native resolution.
  - **Pixelate** presets (`16`, `32`, `64`, `128`, `256` px) apply to the next upload or link, and **Sharp pixels** toggles crisp, non-blurred pixel rendering.
- **Loading & performance**
  - Images load only when visible. Beyond 32 blocks (farther for larger displays), a thumbnail is shown and animations pause.
  - Downloaded images are cached on disk in `powertoolclassic/image_cache` (default 256 MB cap), and client VRAM usage is capped (default 128 MB).
- **Server moderation & privacy**
  - `uploadMode` and `linkMode` each support `off`, `ops`, or `all` (default `all`).
  - Servers can restrict external URLs via `linkAllowedHosts`, and players can opt out on the client via `loadOthersImages` and `loadLinkImages`.
  - Default storage quotas are 32 MB per player and 1 GB server-wide. Operators manage images with `/ptc image`, and all changes are logged to `world/powertoolclassic/images/audit.log`.

---

### Face Mounting

Every display and holographic sign can be mounted flush onto any block face like a cover.

![A flow chart on a wall, a status panel on the front of an Electric Blast Furnace, and a sign, a recipe, and an item on two chests and a crafting table](docs/images/mounted_en.png)

*An image as a wall screen, machine status on the front of the furnace, and a sign, a recipe, and an item on chests and a crafting table.*

- **How to mount**: Hold the display and **sneak + right-click** a block face, or open an existing display's settings, switch **Mount** to **Face**, and choose a side.
- **Behavior & layout**
  - Mounted displays render as flat, collision-free plates with **follow-player** and **double-sided** disabled. Breaking the block behind leaves the plate in place.
  - **Holographic signs & recipe displays**: Rotation snaps to 90° steps, and scale/offset are disabled.
  - **Item, machine status & image displays**: Keep free rotation, scale (up to 16 blocks on the longest side), and offset. They can also switch **Size** between **Auto** and **Fixed** (`4–256` px, 16 px per block, up to 16×16 blocks for wall screens), and share a **Background opacity** setting.
- **Interaction**
  - A **plain right-click** passes through to the block behind (so machine GUIs open normally; if the block behind has no GUI, the display's settings open instead).
  - **Sneak + right-click with an empty hand** always opens the display's settings.
  - For mounted hyperlink or JSON signs on blocks with a GUI, other players **sneak + right-click** to trigger the link or click event.

---

### Examine Holo Glass

Highlights selected block types through walls while held or worn in the helmet slot, making hidden display blocks easy to find.

![The same wall without and with the glass; the glass outlines hidden blocks in light blue](docs/images/examine_glass.png)

*The same spot without the glass (left) and with it (right).*

- **Right-click**: Open the filter menu to toggle highlighted block groups (PowerTool Classic blocks, invisible blocks, command blocks, mob spawners).
- **Sneak + right-click**: Equip directly into the helmet slot.

---

## Permissions, View Distance & Configuration

- **Editing permissions**: By default, only the placer, their GregTech teammates, and operators can edit a display (`placerCanEdit` in `config/powertoolclassic.cfg`). Server limits (scale/offset caps, sign line/length limits, and image limits) sync to clients automatically on login.
- **In-game configuration**: Select **PowerTool Classic** in the mod list and click **Config**. Most changes take effect immediately upon clicking Done.
- **View distance**: `general.viewDistance` (default 64 blocks) applies to all signs and displays—normal-sized and smaller panels hide at 64 blocks, while enlarged panels and large wall screens remain visible up to twice as far, plus any panel offset from its block. Item display tooltips (`item_display.tooltipDistance`, default 24 blocks) follow the same rule.
- **Sharp distance**: `general.sharpDistance` (default 16 blocks) keeps display textures completely sharp within that range and smooths them farther away to reduce flickering.

### Operator Commands

`/ptc` requires operator permission (level 2) and can also be run from the server console. Currently, the only subcommand is `image`:

| Command | Description |
| --- | --- |
| `/ptc image list [player]` | Show total storage usage, followed by the 10 largest images and up to 10 links (filtered to one player if specified) |
| `/ptc image where <hash\|#id\|link>` | List up to 10 displays currently showing the given image or link |
| `/ptc image delete <hash>` | Delete an image; affected displays show "Image removed" |
| `/ptc image purge` | Immediately delete all stored images and image links not used by any display |
| `/ptc image ban <hash\|#id\|link>` / `unban` | Delete an image or block a link and reject it permanently / lift the ban |
| `/ptc image banplayer <name>` / `unbanplayer` | Prevent a player from uploading or setting images / restore permission |

> Tip: Hashes can be shortened to their first 6 or more characters. `#id` refers to the link number shown by `list`. Player names must match players who have previously joined the server.

---

### Configuration Reference

All settings are stored in `config/powertoolclassic.cfg`. Entries marked **(Client)** only affect the local player's machine; all other settings are controlled by the server.

#### `general`

| Key | Default | Range | Description |
| --- | --- | --- | --- |
| `placerCanEdit` | `true` | `true` / `false` | Allow the placer and their GregTech teammates to edit displays (operators always can) |
| `viewDistance` | `64` | 16–256 | Distance (in blocks) at which normal-sized signs and displays stop rendering. Each player's own value applies; a server's value only limits how far away players receive machine status data |
| `sharpDistance` | `16` | 0–64 | **(Client)** Distance (in blocks) within which display textures remain completely sharp before smoothing |
| `canvasMemoryMegabytes` | `128` | 16–2048 | **(Client)** Video memory cap (MB) shared by recipe, machine status, and item displays |
| `enableCraftingRecipes` | `true` | `true` / `false` | Register built-in crafting recipes (requires a game restart) |

#### Common Display Limits

The following keys exist under each display category (`holographic_sign`, `recipe_display`, `machine_status`, `item_display`, `image_display`):

| Key | Default | Range | Description |
| --- | --- | --- | --- |
| `maxScale` | `4` | 0.25–300 (signs: 0–300) | Maximum scale multiplier a player can set (`1` = normal size) |
| `maxOffset` | `4` | 0–300 | Maximum offset along each axis (in blocks) |

#### `holographic_sign`

| Key | Default | Range | Description |
| --- | --- | --- | --- |
| `maxLines` | `10` | 1–64 | Maximum number of lines per sign |
| `maxLineLength` | `256` | 16–1024 | Maximum characters per line (also applies to hyperlink sign text) |
| `placeholderRefreshTicks` | `20` | 5–1200 | Interval (in ticks) between refreshes of sign placeholders. `{tps}`, `{mspt}`, `{wirelessEU}` and `{pollution}` are read at most every 5 seconds, `{lastSeen}`, `{playtime}` and `{activeTime}` at most every minute |
| `disabledPlaceholders` | empty | string list | Placeholders that signs do not fill in, one name per line (e.g. `wirelessEU`); signs show them as written. `{player}` cannot be disabled |
| `allowClickCommands` | `true` | `true` / `false` | Whether `run_command` click events on JSON signs are allowed to run |
| `clickCommandsNeedOperatorEditor` | `true` | `true` / `false` | Restrict `run_command` execution to JSON signs whose content was last changed by an operator |
| `textEffectDistance` | `32` | 0–256 | **(Client)** Distance (in blocks) within which GTNLLib text effects animate; `0` disables them |
| `linkPrefix` | empty | string | **(Client)** Prefix rendered before hyperlink sign text (requires a world restart) |

#### `machine_status`

| Key | Default | Range | Description |
| --- | --- | --- | --- |
| `maxLinkDistance` | `32` | 1–256 | Maximum binding distance (in blocks) between a display and its machine (same dimension only) |
| `refreshTicks` | `20` | 5–200 | Interval (in ticks) between data refreshes for displays being watched |
| `maxCollectsPerTick` | `20` | 1–1000 | Maximum number of machines polled by the server per tick |
| `coordinateInput` | `ops` | `ops` / `all` / `off` | Who may bind a display by entering coordinates |
| `gtOwnerOnly` | `false` | `true` / `false` | Restrict binding to a GregTech machine's owner (and operators) |
| `providerBlacklist` | `squeek.wailaharvestability.` | string list | **(Client)** Waila providers to skip on status displays, matched by class name prefix |

#### `item_display`

| Key | Default | Range | Description |
| --- | --- | --- | --- |
| `tooltipDistance` | `24` | 4–256 | **(Client)** Distance (in blocks) at which a normal-sized item display's tooltip stops rendering |

#### `image_display`

| Key | Default | Range | Description |
| --- | --- | --- | --- |
| `uploadMode` | `all` | `off` / `ops` / `all` | Who may upload new images |
| `linkMode` | `all` | `off` / `ops` / `all` | Who may set an image using a web URL |
| `linkAllowedHosts` | empty | host list | Allowed domains for external image links (subdomains included). Leave empty to allow any public site; localhost and LAN addresses are always blocked unless explicitly listed |
| `playerLinkLimit` | `256` | 1–65536 | Different image links each player may add; links unused for `unusedDeleteHours` stop counting |
| `serverLinkLimit` | `4096` | 1–65536 | Different image links the world may hold |
| `maxFileMegabytes` | `2` | 1–8 | Maximum stored image file size (MB) |
| `maxStaticSide` | `1024` | 64–2048 | Maximum longest side (in pixels) for still images |
| `maxAnimatedSide` | `512` | 32–2048 | Maximum longest side (in pixels) for animated images |
| `maxFrames` | `150` | 2–1000 | Maximum number of frames kept in an animation |
| `maxAnimatedPixels` | `4000000` | 65536–16777216 | Maximum total pixels (`frames × width × height`) for a single animation |
| `playerQuotaMegabytes` | `32` | 1–65536 | Per-player image storage quota (MB) |
| `serverQuotaMegabytes` | `1024` | 1–1048576 | World-wide image storage quota (MB) |
| `playerSendKilobytes` | `16` | 1–4096 | Image transfer limit sent to one player per tick (KB) |
| `serverSendKilobytes` | `128` | 1–65536 | Total image transfer limit sent to all players per tick (KB) |
| `unusedDeleteHours` | `72` | 1–87600 | Hours before an image not shown by any display is automatically deleted |
| `videoMemoryMegabytes` | `128` | 16–2048 | **(Client)** Video memory cap (MB) for image displays |
| `diskCacheMegabytes` | `256` | 16–65536 | **(Client)** Local disk cache cap (MB) for downloaded images |
| `fullImageDistance` | `32` | 4–256 | **(Client)** Distance (in blocks) within which full-resolution images load and animations play (up to 2× farther for larger displays) |
| `loadOthersImages` | `true` | `true` / `false` | **(Client)** When off, images uploaded by other players are neither downloaded nor shown |
| `loadLinkImages` | `true` | `true` / `false` | **(Client)** When off, images set from web URLs are not downloaded |

> When a client and server have different image size limits, the stricter limit is applied during upload.

### Upgrading from 0.3.1

- Signs fill in more [placeholders](#sign-placeholders). An existing sign changes only if its text already contains one of the new names in braces, such as `{time}`.

### Upgrading from 0.1.2

- The sign configuration category was renamed from `signs` to `holographic_sign`, and `placeholderInterval` was renamed to `placeholderRefreshTicks`. Existing config files migrate automatically on startup and keep their values.
- The separate `viewDistance` options for recipe displays and machine status displays were merged into `general.viewDistance`. Old values are not carried over; server owners who customized them should re-apply their preferred distance after updating.

---

## Dependencies

- **Required**: Minecraft 1.7.10 (Forge), [ModularUI2](https://github.com/GTNewHorizons/ModularUI2), [GTNHLib](https://github.com/GTNewHorizons/GTNHLib)
- **Optional Integrations**:
  - [NotEnoughItems (GTNH)](https://github.com/GTNewHorizons/NotEnoughItems) — required for Recipe Display
  - [Waila (GTNH)](https://github.com/GTNewHorizons/waila) — detailed machine information on Machine Status Display
  - [GuideNH](https://github.com/GTNewHorizons/GuideNH) — built-in in-game guidebook (English & Chinese)
  - [GregTech 5 Unofficial](https://github.com/GTNewHorizons/GT5-Unofficial) — teammate editing permissions, scanner readout, optional machine owner verification, and the `{wirelessEU}` and `{pollution}` sign placeholders
  - [ServerUtilities](https://github.com/GTNewHorizons/ServerUtilities) — the `{lastSeen}`, `{playtime}`, `{activeTime}` and `{restart}` sign placeholders
  - [GTNLLib](https://github.com/GTNotLeisure/GTNLLib) — animated text effects such as `&{er}` on holographic signs
  - [ChromaticTooltips](https://github.com/slprime/ChromaticTooltips) — styled tooltips for Item Display

## Building

```bash
./gradlew build
./gradlew test
```

## Credits & License

PowerTool Classic is an unofficial 1.7.10 port adapted from [PowerTool](https://github.com/teaconmc/PowerTool) by TeaCon (IzzelAliz, 3TUSK, xkball), licensed under GPL-3.0. The holographic sign and recipe display features are ported from PowerTool's Minecraft 26.1 NeoForge sources and adapted for Minecraft 1.7.10 starting 2026-12-08.

- The recipe display block texture (`textures/blocks/recipe_display.png`) is PowerTool's `jei_recipe_display_block.png` by xkball, used unchanged under GPL-3.0.
- The holographic sign textures (`textures/blocks/holographic_sign.png`, `holographic_hyperlink.png`, and `holographic_json.png`) are PowerTool's item textures of the same names (added to PowerTool by Zoshsgahdnkc and MalayP), used unchanged under GPL-3.0. Parts of the holographic sign code in PowerTool come from [GlowCase](https://github.com/ModFest/glowcase) by the ModFest team (CC0-1.0); the ported files retain that notice.
- The Examine Holo Glass item texture (`textures/items/examine_holo_glass.png`) is PowerTool's item texture of the same name (added to PowerTool by MalayP), used unchanged under GPL-3.0. The Examine Holo Glass item, screen, and outline rendering are ported from PowerTool code by xkball.
- The pictures shown on the image displays in `docs/images/image_display.gif` come from Wikimedia Commons, resized:
  - [Doge homemade meme](https://commons.wikimedia.org/wiki/File:Doge_homemade_meme.jpg) by Euterpia, [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/).
  - [Charged creeper T&T trailer](https://commons.wikimedia.org/wiki/File:Charged_creeper_T%26T_trailer.jpg) by Xbox MENA, [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/).
  - [Build the Earth](https://commons.wikimedia.org/wiki/File:Build_the_Earth.gif) logo, Copyright (c) 2023 BuildTheEarth, [MIT License](https://github.com/BuildTheEarth/website-frontend/blob/main/LICENSE).

PowerTool Classic is distributed under the GNU General Public License v3.0. See [LICENSE](LICENSE).
