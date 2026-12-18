# PowerTool Classic

English | [简体中文](README_zh.md)

An unofficial Minecraft 1.7.10 / GT New Horizons port of TeaCon's [PowerTool](https://github.com/teaconmc/PowerTool), adding in-world holographic signs, NEI recipe displays, machine status displays, item displays, image displays, and Examine Holo Glass.

## Features & Usage

### Holographic Signs

Project floating text into the world. The placer (and their GregTech teammates) or an operator right-clicks a sign to open its editor.

- **Holographic Sign**: Multi-line floating text with `&` color codes (e.g. `&eyellow &lbold`) and auto-refreshing placeholders:
  - `{online}` — current online player count
  - `{player}` — name of the player viewing the sign
  - `{score:player:objective}` — scoreboard value (use `*` as the player for the highest score)
  - Supports alignment, shadow, background, glow, double-sided rendering, and direction lock.
- **Hyperlink Holographic Sign**: Displays a line of text. Other players can right-click to open an `http://` or `https://` link in their browser (with a confirmation prompt).
- **JSON Holographic Sign**: One vanilla JSON text component per line (same syntax as `/tellraw`), supporting `hoverEvent` (shown below the sign when looking at it) and `clickEvent`. `run_command` runs with the clicking player's permissions and is restricted by default to signs last edited by an operator (configurable).
- **Text effects** (optional GTNLLib): Plain and JSON signs support GTNLLib's animated effect markup, written `&{effect}` in front of the text: `&{er}Rainbow` (exotic rainbow), `&{ba}Gold` (burnished auric), `&{ba;#fc0;2}Fast gold` (own color, double speed); `&r` ends the effect. Effects animate within `holographic_sign.textEffectDistance` (default 32 blocks); farther away, markup is hidden and text renders plain. There is no effect called `rainbow`; the full list of names is in GTNLLib's `TEXT_EFFECTS.md`.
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

Projects a machine's live **Waila** status or **GregTech Scanner** readout into the world (without Waila, displays the machine's name and coordinates).

- **Place & bind**: A **plain right-click** places the display floating and binds to the clicked block; **sneak + right-click** mounts onto that face and binds automatically. Moving the machine together with its mounted display via a Matter Manipulator preserves the binding.
- **Rebind**: Open the display's screen, click **Rebind**, then sneak + right-click the target machine within 30 seconds.
- **By coordinates**: Enter X, Y, and Z directly in the screen (operators only by default, as this bypasses claim protection).
- Switch **Content** between **Waila** and **Scanner** (with **Hide common** to strip generic lines shared by every machine of that kind), and toggle icon, name, details, mod name, and advanced info individually. Target machines must be in the same dimension and within 32 blocks (configurable).

### Item Display

Shows an item in the world, optionally with its full tooltip kept on screen.

- **Set the item**: Right-click the display with an item (the item is not used up), or open the settings with an empty hand and drag an item in from NEI.
- **Display**: 2D icon, 3D model (optionally floating and spinning like a dropped item), or tooltip only. The tooltip can be shown always or only while looking at the display, moved on its own, and include advanced details (like F3+H). Hold Shift while looking to see its Shift page. With ChromaticTooltips installed, the tooltip uses its style.
- Item display tooltips have their own view distance (`item_display.tooltipDistance`).

### Image Display

Shows a PNG, JPG, or animated GIF from your computer or the web to everyone on the server.

- **Choose a picture**: Right-click the display. Put PNG, JPG, or GIF files in `powertoolclassic/images` (via **Open folder**), or enter a file path or `http`/`https` address. A web address can be used as a link (each viewer downloads it directly, which exposes their IP to that site) or uploaded as a copy. The screen previews the processed dimensions, frame count, and estimated VRAM before you press **Upload**.
- **Automatic shrinking**: Pictures are shrunk on your computer to the server's limits (by default 2 MB max file size, still pictures 1024 px, animations 512 px, 150 frames, and ~4 million pixels; extra frames are dropped evenly with playback speed kept). Upscaled pixel art is restored to its original size. **Pixelate** presets (`16, 32, 64, 128, 256` px) apply to the next upload or link, and **Sharp pixels** toggles hard-edge pixel rendering.
- **Performance**: Pictures load only when in view; beyond 32 blocks (farther for larger displays), a thumbnail is shown and animations pause. Downloads are cached on disk (`powertoolclassic/image_cache`, default 256 MB) and VRAM is capped (default 128 MB).
- **Server control**: Both `uploadMode` and `linkMode` support `off`, `ops`, or `all` (default `all`), with optional `linkAllowedHosts` allowlisting and client toggles (`loadOthersImages`, `loadLinkImages`). Default quotas are 32 MB per player and 1 GB server-wide. Operators manage pictures with `/ptc image list|where|delete|purge|ban|unban|banplayer|unbanplayer`; every change is logged to `world/powertoolclassic/images/audit.log`.

### Face Mounting

All displays and signs can be mounted flush onto any block face like a cover:

- **How to mount**: Hold the display and **sneak + right-click** a block face, or switch **Mount** to **Face** in an existing display's settings and pick a side.
- **Behavior**: Renders as a flat, collision-free plate with **follow-player** and **double-sided** disabled. Holographic signs and recipe displays snap rotation to 90° steps with scale and offset disabled; **item, machine status, and image displays** keep free rotation, scale (capped at 16 blocks on the longest side), and offset adjustable, and can switch **Size** between **Auto** and **Fixed** (`4–256` px, 16 px per block, up to 16×16 blocks) for wall screens. These three also share **Background opacity** and a floating **Base** stand toggle. Breaking the block behind leaves the plate in place.
- **Interaction**: A **plain right-click** passes through to the block behind (so machines still open normally; if the block has no GUI, the display's settings open). **Sneak + right-click with an empty hand** always opens the display's settings. For mounted hyperlink/JSON signs on blocks with a GUI, other players sneak + right-click to trigger the link or click event.

### Examine Holo Glass

Highlights selected block types through walls while held or worn in the helmet slot, making hidden display blocks easy to locate.

- **Right-click**: Open the menu to toggle block groups (PowerTool Classic blocks, invisible blocks, command blocks, mob spawners).
- **Sneak + right-click**: Equip directly in the helmet slot.

## Permissions & Configuration

- By default, only the player who placed a display, their GregTech teammates, and operators can edit it (`placerCanEdit` in `config/powertoolclassic.cfg`). Server limits (scale/offset caps, sign line/length limits, and image limits) sync to clients automatically on login.
- Configuration options also cover crafting recipe toggles, JSON sign command restrictions, machine binding distance and GregTech owner checks, and per-display scale/offset limits. The `image_display` section holds upload permissions, picture size limits, quotas, send rates and client memory/cache sizes.
- Settings can also be changed in game: select the mod in the mod list and click Config. Most settings take effect as soon as you click Done.
- The view distance (`general.viewDistance`, default 64 blocks) applies to every sign and display alike: normal-size and smaller ones disappear at 64 blocks, enlarged ones and large wall screens reach up to twice as far, and the distance a panel is offset from its block is added on top. Item display tooltips use `item_display.tooltipDistance` (default 24 blocks) with the same rule.
- The sharp distance (`general.sharpDistance`, default 16 blocks) keeps display pictures fully sharp within that range and smooths them further away to avoid flicker.

### Commands

`/ptc` needs operator permission (level 2) and can also be run from the server console. Its only subcommand so far is `image`:

| Command | What it does |
| --- | --- |
| `/ptc image list [player]` | Totals, then the 10 largest pictures and up to 10 links (or one player's) |
| `/ptc image where <hash\|#id\|link>` | Lists up to 10 displays showing that picture or link |
| `/ptc image delete <hash>` | Deletes a picture; its displays show "Image removed" |
| `/ptc image purge` | Deletes every picture no display uses |
| `/ptc image ban <hash\|#id\|link>` / `unban` | Deletes a picture or blocks a link and keeps refusing it / lifts that |
| `/ptc image banplayer <name>` / `unbanplayer` | Stops a player uploading or setting pictures / lifts that |

A hash can be shortened to its first 6 or more characters. `#id` is the number of a link as shown by `list`. Player names are those of players who have joined this server.

### Configuration reference

All settings live in `config/powertoolclassic.cfg`. "Client" settings only matter on the player's own computer; everything else is decided by the server.

`general`

| Key | Default | Range | Meaning |
| --- | --- | --- | --- |
| `placerCanEdit` | `true` | | The placer and their GregTech teammates may edit; operators always can |
| `viewDistance` | 64 | 16–256 | Blocks at which normal-size signs and displays stop drawing; also how far a player may be from a machine status display to receive its data |
| `sharpDistance` | 16 | 0–64 | Client: blocks within which display pictures stay fully sharp |
| `canvasMemoryMegabytes` | 128 | 16–2048 | Client: video memory for recipe, status and item display pictures |
| `enableCraftingRecipes` | `true` | | Adds the crafting recipes (needs a game restart) |

Every display kind (`holographic_sign`, `recipe_display`, `machine_status`, `item_display`, `image_display`) has:

| Key | Default | Range | Meaning |
| --- | --- | --- | --- |
| `maxScale` | 4 | 0.25–300 (signs 0–300) | Largest scale a player may set (1 = normal size) |
| `maxOffset` | 4 | 0–300 | Largest offset in blocks on each axis |

`holographic_sign`

| Key | Default | Range | Meaning |
| --- | --- | --- | --- |
| `maxLines` | 10 | 1–64 | Lines on one sign |
| `maxLineLength` | 256 | 16–1024 | Characters per line (and for the hyperlink sign text) |
| `placeholderRefreshTicks` | 20 | 5–1200 | Ticks between refreshes of `{online}` and `{score:...}` |
| `allowClickCommands` | `true` | | Whether `run_command` on JSON signs runs at all |
| `clickCommandsNeedOperatorEditor` | `true` | | Only signs last edited by an operator run commands |
| `textEffectDistance` | 32 | 0–256 | Client: blocks within which GTNLLib text effects are drawn; 0 turns them off |
| `linkPrefix` | empty | | Text in front of hyperlink sign text (needs a world restart) |

`machine_status`

| Key | Default | Range | Meaning |
| --- | --- | --- | --- |
| `maxLinkDistance` | 32 | 1–256 | Blocks between a display and its machine |
| `refreshTicks` | 20 | 5–200 | Ticks between data refreshes of a watched display |
| `maxCollectsPerTick` | 20 | 1–1000 | Machines read per server tick |
| `coordinateInput` | `ops` | `ops`, `all`, `off` | Who may bind by typing coordinates |
| `gtOwnerOnly` | `false` | | Only a GregTech machine's owner (and operators) may bind to it |
| `providerBlacklist` | `squeek.wailaharvestability.` | | Waila providers skipped on status panels, by class name prefix |

`item_display`

| Key | Default | Range | Meaning |
| --- | --- | --- | --- |
| `tooltipDistance` | 24 | 4–256 | Client: blocks at which the tooltip of a normal-size item display stops drawing |

`image_display`

| Key | Default | Range | Meaning |
| --- | --- | --- | --- |
| `uploadMode` | `all` | `off`, `ops`, `all` | Who may upload new pictures |
| `linkMode` | `all` | `off`, `ops`, `all` | Who may set a picture from a web link |
| `linkAllowedHosts` | empty | | Sites links may come from (subdomains included); empty allows any public site. Links to this computer or the local network are refused unless listed |
| `maxFileMegabytes` | 2 | 1–8 | Largest stored picture file in MB |
| `maxStaticSide` | 1024 | 64–2048 | Longest side of a still picture in pixels |
| `maxAnimatedSide` | 512 | 32–2048 | Longest side of an animation in pixels |
| `maxFrames` | 150 | 2–1000 | Most frames an animation keeps |
| `maxAnimatedPixels` | 4000000 | 65536–16777216 | Frames × width × height of one animation |
| `playerQuotaMegabytes` | 32 | 1–65536 | Picture storage per player in MB |
| `serverQuotaMegabytes` | 1024 | 1–1048576 | Picture storage for the whole world in MB |
| `playerSendKilobytes` | 16 | 1–4096 | Picture data sent to one player per tick in KB |
| `serverSendKilobytes` | 128 | 1–65536 | Picture data sent to all players together per tick in KB |
| `unusedDeleteHours` | 72 | 1–87600 | Hours after which a picture no display shows is deleted |
| `videoMemoryMegabytes` | 128 | 16–2048 | Client: video memory for image displays |
| `diskCacheMegabytes` | 256 | 16–65536 | Client: downloaded pictures kept on disk in MB |
| `fullImageDistance` | 32 | 4–256 | Client: blocks within which the full picture loads and animations play (bigger displays up to twice as far) |
| `loadOthersImages` | `true` | | Client: when off, pictures uploaded by other players are not shown |
| `loadLinkImages` | `true` | | Client: when off, linked pictures are not downloaded |

When a client and the server disagree on picture limits, the stricter value is used for uploads.

### Upgrading from 0.1.2

- The sign config category was renamed from `signs` to `holographic_sign`, and `placeholderInterval` to `placeholderRefreshTicks`. Old config files are migrated on startup and keep their values.
- The separate `viewDistance` settings of recipe displays and machine status displays were merged into `general.viewDistance`; their old values are not carried over. Server owners who changed them should set the new one after updating.

## Dependencies

- **Required**: Minecraft 1.7.10 (Forge), [ModularUI2](https://github.com/GTNewHorizons/ModularUI2), [GTNHLib](https://github.com/GTNewHorizons/GTNHLib)
- **Optional integrations**:
  - [NotEnoughItems (GTNH)](https://github.com/GTNewHorizons/NotEnoughItems) — required for Recipe Display
  - [Waila (GTNH)](https://github.com/GTNewHorizons/waila) — detailed info on Machine Status Display
  - [GuideNH](https://github.com/GTNewHorizons/GuideNH) — built-in in-game guidebook (English & Chinese)
  - [GregTech 5 Unofficial](https://github.com/GTNewHorizons/GT5-Unofficial) — teammate editing, scanner readout, and optional machine owner verification
  - [GTNLLib](https://github.com/GTNotLeisure/GTNLLib) — animated text effects such as `&{er}` on holographic signs (within `holographic_sign.textEffectDistance`, default 32 blocks)
  - [ChromaticTooltips](https://github.com/slprime/ChromaticTooltips) — item display tooltips in its style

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
