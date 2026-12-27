# Upstream interfaces

What PowerTool Classic uses from other mods, and how to re-check it after a pack update.
Verified 2026-12-19 against GTNH 2.9.2, 2.9.3 and the daily manifest by binary link check and javap. The ServerUtilities section and the wireless network and pollution rows were added later and not checked against the daily manifest.

- **Link**: compiled reference. A change breaks with `NoSuchFieldError` / `NoSuchMethodError`, usually a crash.
- **Reflect**: looked up by name at run time. A change fails soft and logs a warning.
- **Behaviour**: no reference, but we depend on what the mod does.

Supported packs: 2.9.2 and 2.9.3. Code compiles against the 2.9.2 versions and the dev client runs the 2.9.3 ones (`dependencies.gradle`).

## NotEnoughItems (optional, client): 2.8.176 / 2.8.178 / daily 2.9.32

Files: `client/recipe/nei/RecipeSurface`, `RecipeFrame`, `RecipePanels`, `BookmarkSession`; `client/panel/NeiTooltips`, `NeiTooltipBox`.

| Member | Kind | Relied-on behaviour |
|---|---|---|
| `recipe.widget.RecipeWidget` (subclassed): `<init>(RecipeHandlerRef)`, `showAsWidget`, `update`, `setLocation`, `draw(II)`, `getStackMouseOver`, `getRecipeIndex`, `getCyclingStacks`, `getOutputs`; fields `x y w h`, `handler`, `handlerInfo`, `group`, `badgeCache`, `acceptsTooltip`, `lastcycle`; override `getRecipeButtons()` | Link | `draw()` ticks the rotation counter once per `update()`; `lastcycle == -1` until the first draw; `w`/`h` give the page size after `update()` with `showAsWidget(true)`; an empty button list hides the overlay button |
| `RecipeWidget.cycleticks` (up to 2.8.176) / `RecipeWidget.state` then `ViewState.cycleticks` (2.8.177 and later) | Reflect | rotation step = `cycleticks / TICKS_PER_CYCLE` (20, inlined) |
| `theme.UIRecipeTexture.WIDGET`, `drawable.Drawable.draw(IIII)` (2.8.177 and later) | Reflect | sprite `recipe/widget.png`, 6 px margin drawn outside the rectangle; absent means the old frame |
| `ColorUtils.recipeTitle` / `recipeTitleBG` then `.getColor()` (2.8.177 and later) | Reflect | title colours; the type is GTNHLib `ColorResource` (2.8.178) or `ColorUtils$ThemeColor` (daily) |
| `drawable.DrawableBuilder(String,IIII).setSlices.build`, `DrawableResource.draw(IIII)`; texture `nei:textures/gui/recipebg.png` | Link | old frame, 4 px shadow |
| `recipe.RecipeHandlerRef.of(IRecipeHandler, int)` / `handler` / `recipeIndex`; `Recipe$RecipeId.of`, `toJsonObject`, `getResult`, `getIngredients`, `equalsIngredients`; `GuiCraftingRecipe.getCraftingHandlers("recipeId", result, id)` | Link | recipe id JSON round-trips; `RecipeHandlerRef.of(RecipeId)` is avoided because its cache is not thread-safe |
| `recipe.IRecipeHandler`: `getRecipeName`, `getIngredientStacks`, `getAuxiliaryStacks`, `getResultStacks`, `onUpdate`, `handleItemTooltip` | Link | |
| `PositionedStack`: `item`, `items`, `contains`, `getTooltip`, `getBadges`, `getChance`, `getAcceptsLabel`, `CHANCE_FULL` (10000, inlined) | Link | |
| `recipe.Badge.notConsumed` / `notConsumedParallel` / `consumeChance` / `outputChance` / `getTooltip`; `HandlerInfo.getShowBadge` / `getYShift`; `StackInfo.getAmount` | Link | |
| `recipe.AcceptsFollowingTooltipLineHandler.of` / `setLabel` / `tooltipGUID`; `widget.RecipeGroup.getSlotKey` / `getPermutations`; `NEIClientConfig.showCycledIngredientsTooltip` | Link | |
| `NEIClientConfig.isLoaded` | Link | true once the plugin thread has registered all recipe handlers; recipes are looked up only after that |
| `guihook.GuiContainerManager`: `itemDisplayNameMultiline`, `applyItemCountDetails`, `tooltipHandlers`, `drawItem`, `enable2DRender`, `getFontRenderer`; `IContainerTooltipHandler.handleItemTooltip` | Link | handlers tolerate a null gui (we catch `RuntimeException`) |
| `recipe.GuiCraftingRecipe.openRecipeGui`, `GuiUsageRecipe.openRecipeGui`, `GuiRecipe.firstGui` | Link | `firstGui` is the screen NEI was opened from |
| `ItemPanels.bookmarkPanel.getGrid`; `bookmark.BookmarkGrid.size` / `getBookmarkItem`; `BookmarkItem.recipeId` | Link | a new bookmark appears in the grid with its `recipeId` |
| `util.ItemUntranslator.getInstance().getItemStackDisplayName` | Link | |

Past breakages: 2.8.177 moved `cycle` / `cycleticks` / `pinnedIngredients` into `ViewState` (0.2.0 crashed with `NoSuchFieldError`). The same release replaced the preview frame with `UIRecipeTexture.WIDGET` and stopped forcing width >= 166.

Known difference, not fixed yet: NEI 2.8.178 widens the bookmark preview to `max(widget width, title width)` and centres the widget; we still trim the title to the widget width.

## CodeChickenCore / CodeChickenLib (comes with NEI): 1.4.24 / 1.4.24 / daily 1.5.2

Files: `NeiTooltips`, `NeiTooltipBox`, `RecipeSurface`, `RecipeFrame`.

| Member | Kind |
|---|---|
| `lib.gui.GuiDraw`: `drawRect`, `drawStringC`, `drawTooltipBox`, `getTipLine`, `getTipLineId`, `TOOLTIP_HANDLER`, `TOOLTIP_LINESPACE` (inlined) | Link |
| `GuiDraw.tipLineHandlers` (private static List) | Reflect; NEI clears it only when drawing its own tooltip, so we trim what we added |
| `GuiDraw$ITooltipLineHandler.draw` / `getSize`; `lib.colour.LocalizedColours.TOOLTIP_TEXT` | Link |

## ModularUI2 (required): 2.3.97 / 2.3.99 / daily 2.4.7

Files: `client/mui/*`, `client/panel/PanelControls`, `PanelEditor`, every `*Gui` class, `client/config`. Link only.

Classes: `ModularScreen`, `ModularPanel`, `ModularContainer`, `UISettings`, `RecipeViewerSettingsImpl`, `ClientGUI`, `IMuiScreen`, `ITheme.getTextFieldTheme`, `IKey`, `IDrawable`, `IWidget`, `IParentWidget`, `Interactable` (+`Result`), `ModernInteractable.onTextInput`, `IFocusedWidget`, `IGuiAction$MousePressed`, `Widget`, `AbstractWidget`, `ButtonWidget`, `SliderWidget`, `TextWidget`, `Flow`, `DropdownWidget` (+`ToWidget`), `TextFieldWidget`, `ListWidget`, `IPanelHandler`, `RichTooltip`, `GuiDraw`, `GuiTextures.SLOT_ITEM`, `Stencil`, `UITexture.Builder`, `StyledText`, `Alignment`, `Color`, `Area`, `DoubleValue` / `ObjectValue` / `StringValue$Dynamic`, `RecipeViewerGhostIngredientSlot.handleDragAndDrop`, `ModularGuiContext`, `ModularUI$Mods.LWJGL3IFY`, `UpOrDown`. Full member list: `LIST=1 python -I tools/lc.py ...`.

MUI2 2.3.99 requires GTNHLib newer than 0.11.59.

## GTNHLib (required): 0.11.58 / 0.11.60 / daily 0.12.20

| Member | Kind | Files |
|---|---|---|
| `util.FilesUtil.openUri`, `ItemUtil.copyAmount`, `ServerPlayerUtils` (`forAllOnlinePlayers`, `getOnlinePlayers`, `getPlayerName`, `getPlayerUUID`), `ServerThreadUtil.addScheduledTask` | Link | `permission/EditPermission`, `network`, `sign`, `imagedisplay` |
| `color.ColorResource.getColor` (through NEI `ColorUtils`) | Reflect | `RecipeFrame` |
| `client.model.loading.ModelRegistry.registerModid`, `blockstate.registry.BlockPropertyRegistry.registerBlockItemProperty`, `blockstate.core.BlockPropertyTrait`, `blockstate.properties.BooleanBlockProperty` / `DirectionBlockProperty` | Link | `client/panel/DisplayModels` |
| JSON model loading: `multipart` block states, `render_type: translucent` on items, `light_emission`, item `display` transforms (their axes differ from vanilla), `pack_format` 4 or higher | Behaviour | `blockstates/`, `models/block/`, `pack.mcmeta` |

## GT5-Unofficial (optional, both sides): 5.09.54.277 / .279 / daily 5.09.55.87

Files: `status/gregtech/GtInfoData`, `permission/GtTeams`, `sign/GtSignValues` (only loaded when gregtech is present).

| Member | Kind | Relied-on behaviour |
|---|---|---|
| `IGregTechDeviceInformation`: `isGivingInformation`, `getInfoData()` returning `String[]`, `getExtraInfoData(List<String>)`, static `decode(String)` | Link | lines are sent encoded and decoded on the client |
| `IGregTechTileEntity`: `getOwnerUuid`, `getOwnerName`, `canAccessData`, `getMetaTileEntity`; `BaseMetaPipeEntity`, `MTEMultiBlockBase`, `TTMultiblockBase` (class refs) | Link | pipes have no owner |
| `MTEMultiBlockBase.getInfoData`, `TTMultiblockBase.getInfoData` through `MethodHandles.findSpecial` | Reflect | the non-virtual call gives the common lines to hide |
| `common.misc.spaceprojects.SpaceProjectManager.spaceTeams` (`Map<UUID,UUID>`) | Link | read directly; `getLeader` would create entries |
| `common.misc.WirelessNetworkManager.getUserEU(UUID)` | Link | returns the network of the player's team; creates an entry for an unknown player, so `spaceTeams` is asked first |
| `common.pollution.Pollution.hasPollution(Chunk)` / `getPollution(Chunk)` | Link | |

Upcoming break (daily): `getInfoData` becomes `void getInfoData(List<IChatComponent>)`, `getExtraInfoData` likewise, and `decode` is removed. Today that degrades to "no scanner lines" (`LinkageError` is caught), no crash. Needs a second adapter path before GTNH 2.10.

## ServerUtilities (optional, server): 2.5.4 / 2.5.12

File: `sign/ServerUtilitiesValues` (only loaded when serverutilities is present). Link only; a failure shows `-` on the sign and is logged once.

| Member | Relied-on behaviour |
|---|---|
| `lib.data.Universe`: `getNullable`, `getPlayer(UUID)`, `getPlayers`, `world` | null until the server has loaded it |
| `lib.data.ForgePlayer`: `getName`, `getId`, `hasPermission(String)`, `isOnline`, `isVanished`, `lastTimeSeen`, `stats` | `lastTimeSeen` is total world time, set at login and logout; `stats` of an offline player reads a file the first time |
| `ServerUtilitiesPermissions.LEADERBOARD_PREFIX` + `last_seen` / `time_active` / id of the played-time statistic | the leaderboard ids of `ServerUtilitiesLeaderboards` |
| `ServerUtilitiesStats.AFK_TIME`, `task.ShutdownTask.shutdownTime` | ticks; epoch milliseconds, 0 without an automatic restart |

## Waila (optional): 1.19.36 / 1.19.37 / daily 1.20.4

Files: `status/waila/WailaServerBridge`, `client/status/waila/WailaPanelContent`.

| Member | Kind |
|---|---|
| `api.impl.ModuleRegistrar.instance` + `get{Head,Body,Tail,Stack,NBT}Providers`, `has*Providers`, `getSyncedNBTKeys`, `hasSyncedNBTKeys` | Link |
| `api.IWailaDataProvider` (all `getWaila*`, `getNBTData`), `IWailaBlock`, `impl.DataAccessorCommon` (subclassed: `getNBTData`, `isTimeElapsed`), `impl.ConfigHandler.instance`, `utils.AccessHelper.getNBTData`, `utils.NBTUtil.createTag` | Link |
| `overlay.Tooltip(List,ItemStack)` / `(List,boolean)`, `draw`, `draw2nd`; `overlay.OverlayConfig.bgcolor` / `gradient1` / `gradient2`; `overlay.DisplayUtil.renderStack` / `stripWailaSymbols` | Link |
| `overlay.Tooltip` fields `x`, `y`, `offsetX`, `ty`, `maxStringW`, `hasIcon` (package-private), method `getRenderableTotalHeight` (private) | Reflect; missing means a plain text panel |
| Behaviour: `draw` and `draw2nd` start the text at `x + offsetX`, `y + ty` | The panel moves it to its own padding, which repeats Waila's `computePositionAndSize`: ChromaticTooltipsCompat (1.0.46) overwrites that method without padding |
| `TileEntity.classToNameMap` / `field_145853_j` (vanilla) | Reflect |

## Angelica (optional, client): 2.2.46 / 2.2.53 / daily 2.2.56

Files: `client/compat/AngelicaText`, `client/compat/ClientMods`; callers `client/sign/HoloSignRenderer` and every display renderer. Everything is reflection.

| Member | Relied-on behaviour |
|---|---|
| `FontRenderer.angelica$getBatcher()` returning `client.font.BatchingFontRenderer` | present only with Angelica's font renderer |
| `BatchingFontRenderer.beginDeferredBatch` / `endDeferredBatch` | text between the calls is uploaded once, flushing before Angelica's size cap |
| `BatchingFontRenderer.beginCapture(TextMesh)` / `endCapture` / `replay(TextMesh, GlyphSettings)` returning boolean / `fillRect(FFFFI)` | captured text is drawn this frame and can be replayed; `replay` returns false when the mesh is stale or evicted (`RetainedTextStore` evicts after 5 s unused) |
| `client.font.TextMesh`: `<init>()`, `free()`, `isAnimated()`; `client.font.GlyphSettings.current()` | animated meshes are dropped and drawn live |
| `net.coderbot.iris.pipeline.ShadowRenderer.ACTIVE` (public static boolean) | true during the shader shadow pass |
| `rendering.TileEntityRenderBoundsRegistry.registerDynamicClass(String)` | our tile bounds are read every frame |
| Behaviour: tile entities render in pass 0, and those whose `shouldRenderInPass(1)` is true again after translucent terrain (`DisplayBeam`), also with shader packs; our scratch framebuffer is bound and unbound inside a renderer; blended draws with depth mask off | 2.2.53 sorts pass-0 tile entities back to front and flushes batched geometry before blended draws |
| Behaviour: dark mode recolours text inside `RecipeWidget.draw` then `drawForeground` (since 2.2.53) | recipe text follows NEI's theme |

`BatchingFontRenderer`, `TextMesh`, `GlyphSettings` and `TileEntityRenderBoundsRegistry` are byte-identical in the three versions.

## GuideNH (optional): 1.3.60 / 1.3.61 / daily 1.4.16

Data only: `assets/powertoolclassic/guidenh/_en_us` and `_zh_cn`, front matter `navigation:`, tags `ItemImage`, `RecipeFor`, `Row`. Rules since 1.3.61: namespace `[a-z0-9_.-]`, no `:` or leading `/` in the path, page under 3 MB.

## ChromaticTooltips (optional, client): 1.0.38 / 1.0.39 / daily 1.1.1

File: `client/itemdisplay/ChromaticTooltipBox`. Link: `TooltipHandler.createTooltipContext(TooltipRequest, ?)`, `api.TooltipRequest.<init>`, `api.TooltipLines.<init>`, `api.TooltipTarget.ofItem`, `api.TooltipContext` (`setScaleFactor`, `isEmpty`, `getTooltipSize`, `drawAt`), `util.TooltipUtils.getScaledResolution`. ChromaticTooltipsCompat (1.0.44 / 1.0.46) is not referenced; it mixes into NEI `GuiContainerManager.renderToolTips`.

## lwjgl3ify (optional, client): 3.1.0 / 3.1.0 / daily 3.1.1

File: `client/mui/MultiLineTextBox`. Link, guarded by `ModularUI.Mods.LWJGL3IFY.isLoaded()`: `api.InputEvents.beginTextInput`, `endTextInput`, `InputEvents$TextEvent.text`.

## GTNLLib (optional, not in the pack): 1.1.11

No API reference. Behaviour: its FontRenderer mixin draws strings holding effect markup; `client/mui/TextEffectMarkup` mirrors `EffectTextParser` syntax (inline `&{..}`, headers up to 512 chars, `&` colour codes); `HoloSignRenderer` budgets for its 256-mask / 4 M pixel cache and its culling-off drawing.

## Not used

StructureLib, AE2, Hodgepodge, Baubles (dev runtime only), TinkersConstruct.

## Re-check after a pack update

1. Versions: DreamAssemblerXXL `releases/manifests/<version>.json`.
2. Jars: `https://nexus.gtnewhorizons.com/repository/public/com/github/GTNewHorizons/<Mod>/<ver>/<Mod>-<ver>-dev.jar` (ChromaticTooltips under `com/github/slprime`). One folder per pack version.
3. Build the classes in a copy of the repo, then `python -I tools/lc.py <classes dir> <old jars dir> <new jars dir> < /dev/null`. The first jar folder is the baseline.
   - Act on `MISSING_*`, `PRIVATE`, `ABSTRACT_UNIMPL`, `FINAL_SUPER`, `LOST`/`NEW` override and lambda lines.
   - Ignore `ordinal`/`name` on our own enums and `clone` on arrays.
   - `LIST=1` prints every upstream member used.
   - Run it on the last released jar too, to learn what the release already breaks.
4. Reflection: `grep -rnE 'Class\.forName|getMethod\(|getDeclaredField\(|getField\(|findSpecial|ReflectionHelper' src/main/java`, then javap each target in the new jar (the rows marked Reflect). `python -I tools/jdiff.py <old jar> <new jar> [package prefix]` lists changed classes; unchanged classes need no further reading.
5. Inlined constants: `javap -constants` for `TICKS_PER_CYCLE`, `CHANCE_FULL`, `GuiDraw.TOOLTIP_*`.
6. Behaviour: `gh api repos/GTNewHorizons/<repo>/compare/<old>...<new>` and read the diffs of the classes listed here (`RecipeWidget`, `RecipeTooltipLineHandler`, `BatchingFontRenderer`, `RetainedTextStore`, `IGregTechDeviceInformation`, Waila `Tooltip`, the MUI2 widgets we use).
7. In game on the new versions: a recipe display with rotating ingredients (smooth on and off), a machine status display in Waila and scanner mode, an item display with ChromaticTooltips, signs with and without GTNLLib, with a shader pack, then the bench (`./gradlew runClient25 -PptcBench`, see DEVELOPMENT.md).
