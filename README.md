# PowerTool Classic

Holographic signs and in-world NEI recipe displays for Minecraft 1.7.10 / GT New Horizons.

## Status

Stage 0 prototype: checks whether NEI recipe pages (GregTech included) can be drawn outside the NEI
recipe screen, on the HUD, through a framebuffer and in the world. No blocks yet.

## Credits and license

PowerTool Classic is an unofficial 1.7.10 port, adapted from [PowerTool](https://github.com/teaconmc/PowerTool) by TeaCon
(IzzelAliz, 3TUSK, xkball), which is licensed under GPL-3.0. The holographic sign and recipe
display features are ported from PowerTool's Minecraft 26.1 NeoForge sources and modified for
Minecraft 1.7.10 starting 2026-12-08.

The recipe display block texture (`textures/blocks/recipe_display.png`) is PowerTool's
`jei_recipe_display_block.png` by xkball, used unchanged under GPL-3.0.

The holographic sign textures (`textures/blocks/holographic_sign.png`, `holographic_hyperlink.png` and
`holographic_json.png`) are PowerTool's item textures of the same names (added to PowerTool by Zoshsgahdnkc and
MalayP), used unchanged under GPL-3.0. Parts of the holographic sign code in PowerTool come from
[GlowCase](https://github.com/ModFest/glowcase) by the ModFest team (CC0-1.0); the ported files keep that notice.

The Examine Holo Glass item texture (`textures/items/examine_holo_glass.png`) is PowerTool's item texture of the same
name (added to PowerTool by MalayP), used unchanged under GPL-3.0. The Examine Holo Glass item, screen and outline
rendering are ported from PowerTool code by xkball.

PowerTool Classic is distributed under the GNU General Public License v3.0, see [LICENSE](LICENSE).
