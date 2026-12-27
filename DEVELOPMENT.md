# PowerTool Classic developer notes

Minecraft 1.7.10 Forge mod for the GTNH 2.9.2 and 2.9.3 packs. Mod id `powertoolclassic`, root package `com.powertoolclassic`. Required: ModularUI2, GTNHLib. Optional: NEI, Waila, GregTech 5, GuideNH, ChromaticTooltips, GTNLLib, Angelica.

Player-facing documentation is in `README.md`, `README_zh.md` and the GuideNH pages under `src/main/resources/assets/powertoolclassic/guidenh/`. This file is about the code.

## 1. Package map

Code is split by feature. Server-safe code of a feature sits in `com.powertoolclassic.<feature>`; everything that touches rendering, GUIs or `net.minecraft.client` sits in `com.powertoolclassic.client.<feature>`. Classes under `client/` are only ever loaded on a client and carry no class-level `@SideOnly`.

### Both sides (loaded on dedicated servers)

| Package | Owns |
| --- | --- |
| root | `PowerToolClassic` (mod class), `CommonProxy` / `ClientProxy` (start-up order), `Config` (general options, migration from 0.1.2), `CraftingRecipes`, `PtcCommand` (`/ptc` and its `SUBCOMMANDS` table) |
| `panel` | The shared display layer: `BlockDisplay`, `TileDisplay`, `ItemBlockDisplay`, placement data (`PanelPlacement`, `ScreenPlacement`, `SettingsCopy`), geometry (`PanelGeometry`, `PanelMount`, `RenderBounds`), `ViewDistance`, `PlacementLimits` + `PacketLimits` (id 50), `PacketOpenEditor` (id 51), `DisplayEdits`, `SyncSize` |
| `permission` | `EditPermission` (who may edit, GregTech teams through `GtTeams`), `EditGate` (range, rate limits, refusal messages), `EditBudget` (edits per player and second), `PacketEditRights` (id 40) |
| `network` | The one `SimpleNetworkWrapper`, `runOnServerThread`, bounded string read/write (`PacketStrings`), `WebLinks` (http/https check) |
| `sign` | Three holographic signs. `TileHoloSign` and its subclasses are an older, separate implementation: they do not extend `TileDisplay`. `ComponentLimits` refuses JSON lines that would expand without bound. `SignScores` looks up `{score:...}` and searches for the best score once per tick for all signs |
| `recipe` | Recipe display block, tile, settings, update packet. `RecipeJson` refuses recipes that would freeze or crash whoever reads them; both sides check, since a world may hold one saved earlier |
| `status` | Machine status display: binding, `StatusServer` (collects and caches machine data), packets 20-22; `status.waila` and `status.gregtech` hold the optional-mod bridges |
| `itemdisplay` | Item display block, tile, `ItemCodec`, update packet |
| `imagedisplay` | Image display block and tile, and the whole server side of pictures: `ImageStorage`, `ImageIndex`, `ImageTransfers`, `ImageLinks`, `ImageAudit`, `ImageCommand`, file format and resampling, packets 70-78 |
| `glass` | Examine Holo Glass item and its selection packet |

### Client only

| Package | Owns |
| --- | --- |
| `client.panel` | The shared drawing layer for displays: `OffscreenCanvas` (draw GUI content into a texture), `ScreenPanel` + `ContentSurface` (a panel picture and its layout), `PanelStore` / `PanelCache` (per-tile panels and their release), `VideoBudget` (video memory cap), `PanelDraw` (the only place that draws a texture into the world), `PanelControls` / `PanelEditor` (the placement half of every display editor), `DisplayModels` (hands GTNHLib the state its JSON models of the three displays with a base are chosen by), `DisplayBeam` (the light above the base of a placed display), NEI tooltip helpers |
| `client.mui` | Reusable ModularUI2 widgets with no feature names in them: `EditorScreen`, `MultiLineTextBox`, `TextLines`, `GhostItemSlot`, `Widgets`, `TextEffectMarkup` |
| `client.compat` | `ClientMods`: which optional client mods are present, Angelica shadow-pass flag and render-bounds registration; `AngelicaText`: Angelica font batching and retained text meshes, all by reflection |
| `client.config` | In-game config screen, `ServerOptions` (takes the server's options, forgets them on disconnect) |
| `client.permission` | Client copy of the edit rights |
| `client.sign`, `client.recipe` (+ `nei`), `client.status` (+ `waila`), `client.itemdisplay`, `client.imagedisplay`, `client.glass` | Renderer, editor GUI and client state of each feature |

Rule of thumb: a helper used by one feature stays in that feature's package. It moves to `panel`, `client.panel` or `client.mui` only when a second feature needs it, and only if it names no feature.

## 2. Display lifecycle

Applies to recipe, status, item and image displays. Signs follow the same steps with their own classes.

Item, status and image displays also have a base model (`blockstates/*.json`, `models/block/*.json`, drawn by GTNHLib in the world and as an item). `TileDisplay.hidesBase` decides whether a placed display shows it: never when mounted; otherwise while the display has no content (`hasContent`) or the player turned **Base** on. The symbol above the base only shows while there is no content (`TileDisplay.showsSymbol`), so it never covers it. The beam is off until the player turns **Beam** on, and then shows whenever the base does (`TileDisplay.showsBeam`). In the world the display renderers draw it with `DisplayBeam`, in render pass 1 after water and glass, because chunk rendering cuts off its faint edges. Its height follows the content (`DisplayBeam.height`) and its top the content's scale, both within limits. The `display_beam_*` models only light the base of the item. `TileDisplay.hintLift` moves the hint of an empty display above the model. GTNHLib only loads the models from a jar whose `pack.mcmeta` has `pack_format` 4 or higher.

1. **Place.** `ItemBlockDisplay.placeBlockAt` places the block. `BlockDisplay.onBlockPlacedBy` records the placer's facing and UUID (`owner`). `PanelMount.mountSideOnPlace` decides floating or mounted (sneaking mounts on the clicked face). `TileDisplay.onPlaced` is the per-feature hook.
2. **Mount.** A mounted display is a 1/16 plate without collision. `BlockDisplay.onBlockActivated` first offers the click to the block behind (`PanelMount.forwardClickToSupport`); only if that block has no use for it, or the player sneaks with an empty hand, the display handles it.
3. **Open the editor.** The server checks `EditPermission.canEdit` and calls the feature's `onUse`, which sends `PacketOpenEditor`. The client opens a ModularUI2 screen (`EditorScreen`) with the feature's controls plus the shared `PanelEditor` controls.
4. **Edit.** The editor sends the feature's update packet (`PacketUpdate*`). Every such handler runs on the server thread and starts with `DisplayEdits.editable(...)`, which checks in this order: chunk loaded (`blockExists`), tile type, permission and 8-block range (`EditGate.mayEdit`), rate limit (content: one per 250 ms; settings: 40 per second). A refused packet changes nothing, and only its sender is sent the real tile again, so the editor stops showing its own preview. Two players can have the same editor open, so a packet carries the settings next to the ones that editor sent before (`PanelEditor.markSent`, always at the end of the packet), and a sign edit carries only the style that was changed (`TileHoloSign.changes`).
5. **Apply.** `TileDisplay.applyEdit` applies only what differs from the settings sent before and keeps the rest as it is on the server. Settings are always replaced by a clamped copy (`TileDisplay.applySettings` → `SettingsCopy.copy()` + `clamp()`), never changed in place. Render caches compare settings by reference, so in-place changes would not redraw.
6. **Sync.** `TileDisplay.changed()` marks the tile dirty and sends the vanilla tile update packet built by `writeDisplay`. Large content (item NBT) is checked with `SyncSize.fits` first: the vanilla packet breaks above 32767 compressed bytes.
7. **Render.** The feature's `TileEntitySpecialRenderer` gets or builds a panel from its `PanelCache`, draws content into an `OffscreenCanvas` texture when the content key changed, and draws that texture with `PanelDraw.drawTexture`. Renderers skip the shader shadow pass (`ClientMods.isShadowPass`). `TileDisplay.getRenderBoundingBox` is cached in `RenderBounds`.

### View distance

One rule for every sign and display, in `panel/ViewDistance`:

```
reach = base × clamp(size, 1, 2) + offset
```

- `base` is `general.viewDistance` (64). The same function is reused with other bases: `item_display.tooltipDistance`, `image_display.fullImageDistance`, `holographic_sign.textEffectDistance`.
- `size` is the scale factor (floating) or the longest side in blocks (mounted screen). Small displays are not cut short; large ones reach at most twice as far.
- `offset` is how far the panel is moved away from its block.
- The server uses the same rule to decide whether a player is close enough to receive machine status data.

Do not add a second distance rule for a new display kind.

## 3. Server options on the client

The client must clamp editor values the way the server will, so the server sends its options at login, and again to everyone when the host of a single-player or LAN world changes the settings in game.

- `PacketLimits` (id 50) carries, in this fixed order: for each slot 0-4 a `maxScale` double and a `maxOffset` double, then `signMaxLines` int, `signMaxLineLength` int. Slots are sign 0, recipe 1, status 2, item 3, image 4.
- **The order is part of the network format. New fields are appended at the end only.** Both sides read what they know and skip the rest, which keeps 0.1.3 clients and servers compatible.
- Each feature registers its own slot: `PlacementLimits.register(slot, configCategory, minScale)`.
- `PlacementLimits` keeps three values per kind: `own*` (this side's config), `server*` (the connected server's, `NaN` when none) and the effective `maxScale` / `maxOffset`. Never write a server value into a config field.
- `ImageLimits` (id 76) does the same for picture limits; uploads use the stricter of the two sides, link sites come from the server.
- `client/config/ServerOptions` moves these packets to the client thread and clears every server copy on disconnect.

## 4. Image pipeline

### Uploading a file

1. **Import** (client, `ImageImport`, its own thread). Reads a file from `powertoolclassic/images`, a typed path, or downloads an http/https address. Only the header is read first; sources over 32 MB or with absurd declared sizes are refused unread.
2. **Resample** (`ImageResample`, `ImageEncoding`). Shrinks to the effective limits with area averaging on premultiplied alpha. Animations are shrunk to the pixel budget, then frames are dropped evenly with their delays merged. Blown-up pixel art is detected and restored. The Pixelate option shrinks to 16-256 px.
3. **Offer** (`PacketImageOffer`, id 71): SHA-256 and size. If the server already has that hash, the display is bound at once and nothing is sent.
4. **Chunks** (`PacketImageChunk`, id 72): 30000 bytes each, two per tick (`ImageUploads`). The server assembles them in order (`ImageAssembly`); a gap ruins the upload.
5. **Verify and store** (`ImageStorage.store`, one storage thread). The server recomputes the hash, reads only the header to check side, frame and pixel limits, makes the 128 px thumbnail itself from the full image, and writes `<hash>.img` and `<hash>.thumb` atomically into `world/powertoolclassic/images/`. Quotas and bans are checked on the server thread (`ImageTransfers.offerProblem`); refusals are `ImageRefusal` values (lang key + numbers).
6. **Index** (`ImageIndex`, saved as `index.dat`). Each image stores the set of display positions showing it, not a count. A display registers its position in `TileImageDisplay.validate()` and removes it when broken, so chunk reloads, Matter Manipulator moves and copies cannot miscount. An image no position shows is deleted after `unusedDeleteHours`. A position in an unloaded chunk counts as still showing. Bans and links are also saved in `bans_and_links.dat`, numbered by `Revision`: when `index.dat` cannot be read or has a lower number they come from there, and the images from `index.dat.bak` or, failing that, from the stored files.
7. **Audit.** Every upload, bind, unbind, delete and ban is appended to `audit.log` in the same folder.

The stored format is a PNG for stills, or `PTCA` + version + width + height + frame count + per-frame delays + one PNG with the frames stacked top to bottom (`ImageFormat`).

### Showing a picture

1. The tile syncs only the hash (or link id), width, height, frame count and settings: about 100 bytes.
2. The renderer asks `ImageStore` for the picture only when the display is actually drawn. Order: memory → client disk cache (`ImageDiskCache`, `powertoolclassic/image_cache`) → server.
3. A cached server image is shown only after the server confirmed it still has it (`PacketImageRequest.CHECK`). Otherwise an image deleted by an operator would come back from every client's cache.
4. **Transfers** (`ImageTransfers`, server thread): `PacketImageData` (id 75) in 16 KB chunks, limited per player and for the whole server per tick, thumbnails before full images, round-robin between players. The server drops requests past 128 per player, so the client keeps at most 32 open and holds the rest back itself (`ImageStore.sendRequests`). A file is read only when its transfer reaches the front of a queue, and all reads held at once stay under 64 MB.
5. **Decode** on the image loader thread; **textures** are filled by `ImageTextures` on the render thread, about 1 MB of pixels per frame. One texture per animation frame; the frame shown is picked from system time, so all displays of one picture stay in step and nothing is uploaded per frame.
6. **Levels.** Each picture has `ImageParts.THUMBNAIL` and `ImageParts.FULL`. Beyond `ViewDistance.reach(fullImageDistance, size, offset)` only the thumbnail is drawn. Up close the thumbnail is requested first, then the full image. A full image not drawn for 30 s is released; a thumbnail after 5 min.
7. **`VideoBudget` is a hard cap.** `ImageTextures.allocate` calls `makeRoom`; if nothing unseen can be freed, the full image is not loaded and the thumbnail stays; it is decoded again only once enough memory can be freed. Entries drawn in the last 2 s are never freed. Image displays, thumbnails and panel canvases each have their own budget. One panel canvas is also limited to `ScreenPanel.MAX_CANVAS_PIXELS`; larger content is drawn less sharply.

### Link mode

- The server stores only the address in a link table (`ImageIndex.LinkEntry`, ids shown as `#n`); the tile stores the link id. Clients ask for the addresses of displays they are drawing, in batches by position (`ImageLinkTable`, packets 77/78).
- Every viewer downloads the address itself, shrinks it to its own limits and caches the result under `SHA-256(url + "#" + pixelateSide)`. Pictures are also kept by link id so that hash is never computed per frame.
- Redirects are followed by hand (at most 3). **Each hop** is checked again for http/https and for local addresses (`ImageLinks.isLocalHost`: loopback, site-local, link-local, multicast, the shared range 100.64.0.0/10, IPv6 unique-local). A local address is refused unless its host is listed in `linkAllowedHosts`. The allow-list itself is checked by the server on the address the player typed (`ImageLinks.problem`), not on redirect targets.
- A link's cached picture is shown at once. The first time it is drawn after joining, the address is downloaded again in the background, one link at a time, and the picture is replaced if it changed (`ImageStore.refreshNextLink`).
- Banning a link keeps its entry so it stays refused. A link the server no longer knows is answered with an empty, banned link, so clients show a removed image instead of waiting forever.

### Threads

| Thread | Does |
| --- | --- |
| Server thread | Index, transfers, quotas, all packet effects |
| Storage worker (server) | File reads and writes, hashing, thumbnails, audit log |
| Image loader (client) | Disk cache, decoding |
| Importer (client) | Resampling of what this player imports |
| Link importer (client) | Resampling of links other players placed, so they never hold up the player's own import |
| Downloads (client, at most 8 for this player's imports and 8 for links other players placed) | Fetching links. One that misses its 30 s deadline is left behind on its thread |
| Render thread (client) | Texture creation and upload |

FML 1.7.10 queues packets and runs their handlers on the server or client thread, not on the network thread. Handlers still go through `PowerToolClassicNetwork.runOnServerThread` or `Minecraft.func_152344_a`, which run a task at once when already on that thread. Worker threads must use them to hand results back.

## 5. Sign placeholders, text effects and GTNLLib

### Placeholders

- `SignPlaceholder` lists the names, their arguments and how often each is read. `SignText` splits the lines of a sign once and keeps the last value of each placeholder. `SignValues` reads the values on the server; `GtSignValues` and `ServerUtilitiesValues` are only loaded with those mods.
- Every viewer gets the same lines, so what depends on the viewer (language, name) or changes all the time (world time) travels as a marker such as `{@duration:130}` or `{@worldTime}`. `ViewerText` turns markers into text in the renderer, and on the server when a click command runs.
- A sign with a world time marker rebuilds its `Cache`, and with it the retained mesh, when the shown time changes.
- `{player}`, `{online}` and `{score:..}` keep their older rules for wrong arguments and a leading `&`, since signs in worlds rely on them (`SignPlaceholder.isOriginal`).
- Values change after a sign was saved, so each refresh checks the packet size again (`TileHoloSign.canShow`).
- To add one: a new `SignPlaceholder`, its case in `SignValues.read`, its description in both lang files (the editor's list is built from them), both READMEs and both guide pages.

### Text effects

- GTNLLib is optional (`after:gtnllib` in `@Mod`). There is no compile dependency: GTNLLib hooks the shared font renderer and animates any drawn string that contains effect markup such as `&{er}Text`.
- `client/mui/TextEffectMarkup` is the only place that knows the markup: detect it, strip it, convert `&c` color codes, and split typed text so the editor shows markup as plain text.
- `HoloSignRenderer` keeps two versions of every line (with and without markup) and draws the plain one when GTNLLib is missing, the sign is beyond `textEffectDistance`, or the frame's effect budget is used up.
- The budget exists because GTNLLib keeps at most 256 effect masks and 4 million mask pixels; beyond that it rebuilds masks every frame. Per frame at most 6000 font units of width and 128 lines get effects. After a frame that ran out, the effect distance shrinks (×0.85, floor 0.25) and slowly grows back.
- GTNLLib draws effect text with face culling off, so the renderer itself skips a locked sign seen from behind.
- Effect names come from GTNLLib (`TEXT_EFFECTS.md` in its repository). There is no `rainbow`; use `er` / `exotic_rainbow`.
- `dependencies.gradle` has GTNLLib as a runtime-only dev dependency from jitpack, so dev builds need network access.

### Sign text under Angelica

Angelica replaces the vanilla font renderer with a batching one. Drawn naively, signs are its worst case: every `drawString` outside a batch is its own batch, and once a frame's text passes Angelica's cap of 16384 glyph quads, every batch end re-uploads the whole accumulated buffer (about 2.4 MB) to the GPU. 64 ordinary signs ran at 15 FPS that way. `AngelicaText` (reflection only, no compile dependency; every call disables itself on the first error) gives `HoloSignRenderer` three levels:

1. **Retained mesh** (Angelica 2.2.46 and later): a sign whose lines carry no live effect is captured once into an Angelica `TextMesh` (background bars through `fillRect`, then the text) and replayed every frame from Angelica's GPU copy. Replay applies the current matrix, so billboard and double-sided signs share one mesh. The mesh is recaptured when the sign's `Cache` is rebuilt (text, placeholder or language change) or when colour, shadow, background, alignment, unicode font or layout offset differ from the captured key. Captures run inside a deferred batch (a capture alone skips its flush check, and 192 captures in one frame then cost 160 ms) and at most 8 run per frame, so a chunk full of new signs does not freeze one frame; uncaptured signs draw live meanwhile. A mesh that fails to replay 4 times in a row, or that Angelica marks animated (`&k` text), stops trying and draws live. Meshes not drawn for 10 s are freed (native memory).
2. **Deferred batch** (older Angelica, effect lines, hover text): the sign's lines are drawn inside `beginDeferredBatch` / `endDeferredBatch`, which flushes before the cap. This is what Angelica's own vanilla sign renderer uses.
3. **Plain** (no Angelica): vanilla `drawString` per line, unchanged.

GTNLLib effect lines are never captured or batched; they animate every frame through GTNLLib's own shader.

## 6. Persisted names: never change

Released (0.1.3, image displays in 0.2.0) and stored in worlds, configs or resource packs. Renaming any of these needs a migration (config: `Config.migrate` plus a `ConfigMigrationTest` assertion and a README upgrade note).

- **Block and item registry names:** `holographic_sign`, `link_holographic_sign`, `raw_json_holographic_sign`, `recipe_display`, `machine_status`, `item_display`, `image_display`, `examine_holo_glass`. Tile entity ids are `powertoolclassic:<same name>`.
- **Sign placeholder names** (`SignPlaceholder`): signs are saved as written.
- **Config categories and keys.** Category name = registry name (`holographic_sign`, `recipe_display`, `machine_status`, `item_display`), plus `image_display` and `general`. `holographic_sign.textEffectDistance` is released too.
- **NBT keys:** the `TAG_*` constants in `TileDisplay`, `PanelPlacement`, `ScreenPlacement`, `TileHoloSign` (lower-case keys such as `lock`, `bidirectional`; the Java fields were renamed, the keys were not), `TileHoloSignLink`, `TileRecipeDisplay` (including `Theme`, still read and written although themes were removed), `TileMachineStatus`, `TileItemDisplay`, `TileImageDisplay`, `ImageIndex`, `ItemExamineGlass`; the stored image file format.
- **Packet ids:** recipe 0; sign 10, 11; status 20-22; glass 30; edit rights 40; limits 50; open editor 51; item 60; image 70-78. Add new ids, never reuse or renumber. Packet 50's field order is fixed (section 3).
- **Lang keys** of released features (resource packs and txloader translations refer to them).

## 7. Adding a display kind

1. **Package** `com.powertoolclassic.<name>` and `com.powertoolclassic.client.<name>`.
2. **Feature class** (like `ItemDisplays`): `REGISTRY_NAME`, `CONFIG_CATEGORY = REGISTRY_NAME`, packet id constants (a new block of ids), `preInit()` registering block, item block, tile entity and packets, `loadConfig(Configuration)`.
3. **Settings** class extending `PanelPlacement` (plain panel) or `ScreenPlacement` (size modes, opacity, base) and implementing `SettingsCopy`.
4. **Tile** extending `TileDisplay<Settings>`: `writeDisplay`, `readDisplay`, `computeRenderBounds`.
5. **Block** extending `BlockDisplay<Tile>` (`onUse` opens the editor) and an item block extending `ItemBlockDisplay`.
6. **Placement limits:** `PlacementLimits.register(nextSlot, CONFIG_CATEGORY, minScale)`. Once the current packet 50 layout (five slots, then the two sign fields) is released, a sixth slot cannot simply raise `PlacementLimits.SLOTS`: that would insert two doubles in the middle. `PacketLimits` must then write and read the new slot's doubles at the **end**, after the sign fields.
7. **Update packet** whose handler runs on the server thread and starts with `DisplayEdits.editable`.
8. **Wire up:** `CommonProxy.preInit`, `Config.CATEGORIES` and `Config.sync`, `ClientProxy.init`, `CraftingRecipes`.
9. **Client:** `<Name>Client.init()` registering the renderer and `ClientMods.registerChangingBounds(Tile.class)`; a renderer using `PanelCache` + `PanelDraw`; an editor built from `EditorScreen` + `PanelEditor`, registered with `PanelEditor.register(Tile.class, Gui::open)` so `PacketOpenEditor` finds it.
10. **Examine Holo Glass:** nothing to do; it highlights every block registered under this mod id.
11. **Resources:** textures, `en_US.lang` and `zh_CN.lang` (block name, GUI keys, `powertoolclassic.config.<category>` and every key with `.tooltip`), GuideNH page in `_en_us` and `_zh_cn`, index entries.
12. **Docs and tests:** README sections and config tables (both languages), settings clamp test, packet round-trip test. `LangFilesTest` checks that both lang files have the same keys and that every config entry has a label and tooltip.

## 8. Build, test, dedicated-server check

```bash
./gradlew spotlessApply   # formatting; also removes unused imports
./gradlew build           # compile + tests + jar
./gradlew test            # unit tests only (src/test, JUnit 5)
./gradlew runClient25     # dev client on Java 25
```

Code compiles against the GTNH 2.9.2 versions and the dev client runs the 2.9.3 ones (comment at the top of `dependencies.gradle`). Everything the mod uses from other mods, and how to re-check it after a pack update, is in `UPSTREAM.md`.

Before a release, run the link check of `UPSTREAM.md` (step 3) against both supported packs. 0.2.0 compiled fine yet crashed on 2.9.3 because NEI moved a field the code read directly.

**Never run gradle in this checkout while a dev client started from it is open.** A build rewrites the dev jar under the running client and crashes it. Close the client first, or build in a copy.

### Performance bench

`src/bench` holds a separate dev-only mod (`ptcbench`) that measures frame times for 20+ scenes (signs, recipes, items, status, images, a mixed wall). It is not in the release jar: the `bench` source set joins the client run only with `-PptcBench`.

1. Put a file named `ptc_bench.flag` in the run folder (`run/client`). Empty or `bench` runs every scene; otherwise list one scene name per line (the empty baseline always runs first).
2. Close any client running from this checkout (or use a copy), then `./gradlew runClient25 -PptcBench`. Add `-PptcBenchProfile` to record a Java Flight Recorder file `ptc_bench.jfr`.
3. The client creates a flat world `ptc_bench` (deleted and recreated every run), runs the scenes, writes `ptc_bench_report.txt` and a screenshot per scene into `screenshots/`, and quits.
4. **Delete `ptc_bench.flag` afterwards**, or the next normal client start runs the bench and quits.

The first scene of each kind includes one-time loading (glyph pages, recipe panels, images) in its `warmMax`, so compare first-frame times only between runs with the same scene order. Read the screenshots too: a scene that suddenly matches the empty baseline may simply not be drawing.

### Dedicated-server check

Required after any change that could load a client class on the server (packets, proxies, new classes referenced from common code).

1. Copy the repository to a scratch folder, leaving out `build`, `.gradle`, `run`, `docs` and `.git`.
2. In the copy's `dependencies.gradle`, delete the Angelica `runtimeOnlyNonPublishable` line. Angelica is client-only and crashes `runServer` in `ThreadedBlockData` before this mod is involved.
3. Put `eula.txt` (`eula=true`) and `server.properties` (`online-mode=false`) into the copy's `run/server/`. RetroFuturaGradle otherwise asks both questions on stdin before the server starts.
4. Run `./gradlew runServer25` in the copy (network needed: GTNLLib comes from jitpack, so no `--offline`).
5. Wait for `Done (` in the log, run `/ptc image list`, then send `stop`. When piping input, send `stop` only after `Done (` appeared, and check the process exit status, not just the log.

### Source rules that tooling does not enforce

- Java sources stay ASCII. Where a non-ASCII character is needed, write it as a number (`(char) 0x2063`), not as a literal or a `\u` escape.
- Comments are English, rare, and only for things the code cannot say (other mods' quirks, thread or GL-state requirements, performance traps, compatibility).
- No fully qualified class names in code, no package-private or `final` classes (records excepted).
- Every user-visible string is a lang key, added to both lang files.
