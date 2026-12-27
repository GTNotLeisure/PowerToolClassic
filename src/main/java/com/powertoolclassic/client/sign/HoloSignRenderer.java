/*
 * Parts of this Java source file are from GlowCase project, maintained by ModFest team,
 * licensed under CC0-1.0 per its repository.
 * You may find the original code at https://github.com/ModFest/glowcase
 * Adapted from PowerTool's HolographicSignBlockEntityRenderer, LinkHolographicSignBlockEntityRenderer and
 * RawJsonHolographicSignBlockEntityRenderer (TeaCon, GPL-3.0), modified for Minecraft 1.7.10 starting 2026-12-08.
 */
package com.powertoolclassic.client.sign;

import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.event.HoverEvent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.compat.AngelicaText;
import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.mui.TextEffectMarkup;
import com.powertoolclassic.client.panel.ItemTooltips;
import com.powertoolclassic.client.panel.PanelDraw;
import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.PanelGeometry.Pose;
import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.sign.TileHoloSign;
import com.powertoolclassic.sign.TileHoloSign.Align;
import com.powertoolclassic.sign.TileHoloSign.TextSize;
import com.powertoolclassic.sign.TileHoloSignLink;
import com.powertoolclassic.sign.TileHoloSignPlain;
import com.powertoolclassic.sign.TileHoloSignRawJson;
import com.powertoolclassic.sign.ViewerText;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class HoloSignRenderer extends TileEntitySpecialRenderer {

    private static final float DEPTH_SCALE = 0.25F;
    private static final int BACKGROUND_COLOR = 0x40000000;
    private static final int LINE_SPACING = 2;
    // GTNLLib keeps at most 256 effect masks and 4 million mask pixels; past that it rebuilds masks every frame, so
    // effect text drawn per frame is capped in font units and in lines, and signs over the cap draw plain.
    private static final int EFFECT_WIDTH_BUDGET = 6000, EFFECT_LINE_BUDGET = 128;
    // After a frame that ran out, effects pull in closer and only slowly reach back out, so signs near the player
    // keep their effects and nothing flickers when turning around.
    private static final float EFFECT_REACH_SHRINK = 0.85F, EFFECT_REACH_GROW = 0.005F, MIN_EFFECT_REACH = 0.25F;
    private static final long HOVER_REFRESH_TICKS = 10;
    private static final float MOUNTED_MAX_SCALE_FACTOR = 2, MOUNTED_FILL = 0.94F;
    private static final String UNDERLINE = EnumChatFormatting.UNDERLINE.toString();
    private static final int MAX_MESH_MISSES = 4, MESH_CAPTURES_PER_FRAME = 8;
    private static final long MESH_IDLE_NANOS = 10_000_000_000L, MESH_SWEEP_NANOS = 1_000_000_000L;
    private static final List<Cache> MESHES = new ObjectArrayList<>();
    private static long lastMeshSweep;
    private static int capturesLeft = MESH_CAPTURES_PER_FRAME;

    private static int resourceRevision;
    private static int effectWidthLeft = EFFECT_WIDTH_BUDGET, effectLinesLeft = EFFECT_LINE_BUDGET;
    private static float effectReach = 1;
    private static boolean ranOut;

    // Translated JSON lines are cached per sign, so a language change has to rebuild them.
    public static void onResourcesReloaded() {
        resourceRevision++;
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        effectReach = ranOut ? Math.max(MIN_EFFECT_REACH, effectReach * EFFECT_REACH_SHRINK)
            : Math.min(1, effectReach + EFFECT_REACH_GROW);
        ranOut = false;
        effectWidthLeft = EFFECT_WIDTH_BUDGET;
        effectLinesLeft = EFFECT_LINE_BUDGET;
        capturesLeft = MESH_CAPTURES_PER_FRAME;
        final long now = System.nanoTime();
        if (now - lastMeshSweep > MESH_SWEEP_NANOS) {
            lastMeshSweep = now;
            MESHES.removeIf(cache -> {
                if (cache.mesh != null && now - cache.meshUsedNanos <= MESH_IDLE_NANOS) return false;
                cache.freeMesh();
                cache.meshListed = false;
                return true;
            });
        }
    }

    private static class Cache {

        private final int signRevision;
        private final boolean showsWorldTime;
        private final long worldMinute;
        private final int resourceRevision = HoloSignRenderer.resourceRevision;
        private final List<String> effectLines = new ObjectArrayList<>(), plainLines = new ObjectArrayList<>();
        private final List<HoverEvent> hovers = new ObjectArrayList<>();
        private final List<ItemStack> hoverItems = new ObjectArrayList<>();
        private boolean hasEffects;
        private int[] widths, plainWidths, sizedFor;
        private int effectWidth, effectLineCount;
        private boolean widthsUnicode;
        private List<String> hoverDrawn;
        private int[] hoverWidths;
        private long hoverBuiltTick = Long.MIN_VALUE;
        private boolean hoverAdvanced, hoverUnicode, hoverEffects;
        private Object mesh;
        private boolean meshFailed, meshListed, meshShadow, meshBackground, meshUnicode;
        private int meshMisses, meshColor, meshTop;
        private Align meshAlign;
        private long meshUsedNanos;

        private Cache(TileHoloSign sign, World world) {
            this.signRevision = sign.revision;
            this.showsWorldTime = ViewerText.showsWorldTime(sign.shownLines);
            this.worldMinute = ViewerText.worldMinute(world);
        }

        private boolean meshMatches(TileHoloSign sign, FontRenderer font, int top) {
            return meshColor == sign.color && meshShadow == sign.dropShadow
                && meshBackground == sign.renderBackground
                && meshAlign == sign.align
                && meshUnicode == font.getUnicodeFlag()
                && meshTop == top;
        }

        private void keepMeshKey(TileHoloSign sign, FontRenderer font, int top) {
            meshColor = sign.color;
            meshShadow = sign.dropShadow;
            meshBackground = sign.renderBackground;
            meshAlign = sign.align;
            meshUnicode = font.getUnicodeFlag();
            meshTop = top;
        }

        private void freeMesh() {
            AngelicaText.free(mesh);
            mesh = null;
            meshMisses = 0;
        }
    }

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (!(tile instanceof TileHoloSign sign) || ClientMods.isShadowPass()) return;
        final Minecraft mc = Minecraft.getMinecraft();
        final Cache cache = getCache(mc, sign);
        final boolean showHover = sign instanceof TileHoloSignRawJson && isSignLookedAt(mc, sign);
        if (cache.effectLines.isEmpty()) return;
        final FontRenderer font = func_147498_b();
        if (font == null) return;
        final boolean effectsNear = ClientMods.gtnlLibLoaded && isWithinEffectDistance(sign, x, y, z);
        final List<String> drawn;
        final int[] widths;
        if (showHover) {
            refreshHover(mc, font, cache, effectsNear);
            drawn = cache.hoverDrawn;
            widths = cache.hoverWidths;
        } else {
            if (cache.widthsUnicode != font.getUnicodeFlag()) {
                cache.widths = cache.plainWidths = null;
                cache.widthsUnicode = font.getUnicodeFlag();
            }
            if (cache.hasEffects && effectsNear && cache.widths == null) measureEffects(font, cache);
            final boolean fits = cache.effectWidth <= effectWidthLeft && cache.effectLineCount <= effectLinesLeft;
            if (cache.hasEffects && effectsNear && !fits) ranOut = true;
            if (cache.hasEffects && effectsNear && fits) {
                effectWidthLeft -= cache.effectWidth;
                effectLinesLeft -= cache.effectLineCount;
                drawn = cache.effectLines;
                widths = cache.widths;
            } else {
                if (cache.plainWidths == null) cache.plainWidths = measure(font, cache.plainLines);
                drawn = cache.plainLines;
                widths = cache.plainWidths;
            }
            if (cache.sizedFor != widths) {
                cache.sizedFor = widths;
                sign.textSize = new TextSize(
                    cache.signRevision,
                    maxWidth(widths),
                    drawn.size() * (font.FONT_HEIGHT + LINE_SPACING));
            }
        }
        final boolean batch = !(cache.hasEffects && effectsNear && drawn != cache.plainLines);
        final Cache retained = drawn == cache.plainLines ? cache : null;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            final int mainCount = cache.effectLines.size();
            if (sign.isMounted()) {
                renderMounted(font, sign, drawn, widths, retained, batch, x, y, z);
                return;
            }
            renderFace(font, sign, drawn, widths, retained, batch, mainCount, x, y, z, false);
            if (sign.doubleSided && sign.lockDirection)
                renderFace(font, sign, drawn, widths, retained, batch, mainCount, x, y, z, true);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static boolean isWithinEffectDistance(TileHoloSign sign, double x, double y, double z) {
        if (HoloSigns.textEffectDistance <= 0) return false;
        final double base = HoloSigns.textEffectDistance * effectReach;
        final double reach = sign.reach(base);
        final double dx = x + 0.5, dy = y + 0.5, dz = z + 0.5;
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }

    private static void refreshHover(Minecraft mc, FontRenderer font, Cache cache, boolean effects) {
        final long tick = mc.theWorld == null ? 0 : mc.theWorld.getTotalWorldTime();
        final boolean advanced = mc.gameSettings.advancedItemTooltips, unicode = font.getUnicodeFlag();
        if (cache.hoverDrawn != null && tick - cache.hoverBuiltTick < HOVER_REFRESH_TICKS
            && cache.hoverAdvanced == advanced
            && cache.hoverUnicode == unicode
            && cache.hoverEffects == effects) return;
        final List<String> drawn = new ObjectArrayList<>();
        for (int i = 0; i < cache.effectLines.size(); i++) {
            drawn.add((effects ? cache.effectLines : cache.plainLines).get(i));
            for (String hoverLine : getHoverLines(mc, cache, i)) {
                drawn.add(effects ? hoverLine : TextEffectMarkup.strip(hoverLine));
            }
        }
        cache.hoverDrawn = drawn;
        cache.hoverWidths = measure(font, drawn);
        cache.hoverBuiltTick = tick;
        cache.hoverAdvanced = advanced;
        cache.hoverUnicode = unicode;
        cache.hoverEffects = effects;
    }

    // A sign bigger than the whole budget would never get effects, so its lines past the budget are drawn plain.
    private static void measureEffects(FontRenderer font, Cache cache) {
        cache.widths = measure(font, cache.effectLines);
        cache.effectWidth = 0;
        cache.effectLineCount = 0;
        for (int i = 0; i < cache.widths.length; i++) {
            final String plain = cache.plainLines.get(i);
            if (cache.effectLines.get(i)
                .equals(plain)) continue;
            if (cache.effectWidth + cache.widths[i] > EFFECT_WIDTH_BUDGET
                || cache.effectLineCount + 1 > EFFECT_LINE_BUDGET) {
                cache.effectLines.set(i, plain);
                cache.widths[i] = font.getStringWidth(plain);
                continue;
            }
            cache.effectWidth += cache.widths[i];
            cache.effectLineCount++;
        }
    }

    private static int[] measure(FontRenderer font, List<String> lines) {
        final int[] widths = new int[lines.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = font.getStringWidth(lines.get(i));
        }
        return widths;
    }

    private static void renderFace(FontRenderer font, TileHoloSign sign, List<String> lines, int[] widths,
        Cache retained, boolean batch, int mainCount, double x, double y, double z, boolean backFace) {
        final float yaw = backFace ? sign.yRotate + 180 : sign.yRotate;
        final float pitch = backFace ? -sign.xRotate : sign.xRotate;
        // GTNLLib draws effect text with face culling off, so a locked face seen from behind is skipped here.
        if (sign.lockDirection && !isFrontSeen(yaw, pitch, backFace ? -sign.zOffset : sign.zOffset, x, y, z)) return;
        GL11.glPushMatrix();
        GL11.glTranslated(x + 0.5, y + 0.5, z + 0.5);
        if (sign.lockDirection) {
            GL11.glRotatef(yaw, 0, 1, 0);
            GL11.glRotatef(pitch, 1, 0, 0);
        } else {
            GL11.glRotatef(-RenderManager.instance.playerViewY, 0, 1, 0);
            GL11.glRotatef(RenderManager.instance.playerViewX, 1, 0, 0);
        }
        GL11.glTranslatef(backFace ? -sign.xOffset : sign.xOffset, sign.yOffset, 0);
        final float scale = TileHoloSign.TEXT_SCALE * sign.scale;
        GL11.glScalef(-scale, -scale, -DEPTH_SCALE);
        GL11.glTranslatef(0, 0, (backFace ? sign.zOffset : -sign.zOffset) * 4);
        final int lineHeight = font.FONT_HEIGHT + LINE_SPACING;
        drawLines(
            font,
            sign,
            lines,
            widths,
            retained,
            batch,
            maxWidth(widths),
            (-mainCount * lineHeight + LINE_SPACING) / 2);
        GL11.glPopMatrix();
    }

    private static boolean isFrontSeen(float yaw, float pitch, float depth, double x, double y, double z) {
        final double yawAngle = Math.toRadians(yaw), pitchAngle = Math.toRadians(pitch);
        final double normalX = Math.cos(pitchAngle) * Math.sin(yawAngle), normalY = -Math.sin(pitchAngle);
        final double normalZ = Math.cos(pitchAngle) * Math.cos(yawAngle);
        return normalX * (x + 0.5) + normalY * (y + 0.5) + normalZ * (z + 0.5) + depth > 0;
    }

    private static void renderMounted(FontRenderer font, TileHoloSign sign, List<String> lines, int[] widths,
        Cache retained, boolean batch, double x, double y, double z) {
        final double relX = x + PanelMount.centerX(sign.mountSide);
        final double relY = y + PanelMount.centerY(sign.mountSide);
        final double relZ = z + PanelMount.centerZ(sign.mountSide);
        final Pose pose = Pose.mounted(sign.mountSide, sign.facing, sign.yRotate);
        if (PanelGeometry.isViewedFromBack(pose, relX, relY, relZ)) return;
        final int lineHeight = font.FONT_HEIGHT + LINE_SPACING;
        final int maxWidth = maxWidth(widths);
        final int textHeight = lines.size() * lineHeight - LINE_SPACING;
        final float scale = Math.min(
            TileHoloSign.TEXT_SCALE * MOUNTED_MAX_SCALE_FACTOR,
            Math.min(MOUNTED_FILL / (maxWidth + 2), MOUNTED_FILL / (textHeight + 2)));
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glTranslated(relX, relY, relZ);
        PanelDraw.applyPose(pose);
        GL11.glScalef(scale, -scale, scale);
        drawLines(font, sign, lines, widths, retained, batch, maxWidth, -textHeight / 2);
        GL11.glPopMatrix();
    }

    private static int maxWidth(int[] widths) {
        int maxWidth = 0;
        for (int width : widths) {
            maxWidth = Math.max(maxWidth, width);
        }
        return maxWidth;
    }

    private static void drawLines(FontRenderer font, TileHoloSign sign, List<String> lines, int[] widths,
        Cache retained, boolean batch, int maxWidth, int firstTop) {
        final int lineHeight = font.FONT_HEIGHT + LINE_SPACING;
        // The shadow and the text share one plane, so writing depth makes them z-fight.
        GL11.glDepthMask(false);
        if (retained == null || !drawRetained(font, sign, retained, lines, widths, maxWidth, firstTop)) {
            if (sign.renderBackground) drawBackgrounds(sign, lines, widths, maxWidth, firstTop, lineHeight);
            final Object batcher = batch ? AngelicaText.beginBatch(font) : null;
            try {
                drawText(font, sign, lines, widths, maxWidth, firstTop);
            } finally {
                AngelicaText.endBatch(batcher);
            }
        }
        GL11.glDepthMask(true);
    }

    // Laying text out is most of a sign's cost under Angelica, so plain text is captured once into a mesh that
    // Angelica keeps on the GPU and replays each frame; a mesh that keeps failing falls back to live text.
    private static boolean drawRetained(FontRenderer font, TileHoloSign sign, Cache retained, List<String> lines,
        int[] widths, int maxWidth, int firstTop) {
        if (retained.meshFailed || !AngelicaText.meshesSupported()) return false;
        if (retained.mesh != null && !retained.meshMatches(sign, font, firstTop)) retained.freeMesh();
        retained.meshUsedNanos = System.nanoTime();
        if (retained.mesh != null && AngelicaText.replay(font, retained.mesh)) {
            retained.meshMisses = 0;
            return true;
        }
        if (capturesLeft <= 0) return false;
        if (retained.mesh != null && ++retained.meshMisses > MAX_MESH_MISSES) {
            retained.freeMesh();
            retained.meshFailed = true;
            return false;
        }
        if (retained.mesh == null) {
            retained.mesh = AngelicaText.newMesh();
            if (retained.mesh == null) return false;
            retained.keepMeshKey(sign, font, firstTop);
            if (!retained.meshListed) MESHES.add(retained);
            retained.meshListed = true;
        }
        final Object batcher = AngelicaText.beginCapture(font, retained.mesh);
        if (batcher == null) return false;
        capturesLeft--;
        try {
            if (sign.renderBackground) fillBackgrounds(batcher, sign, lines, widths, maxWidth, firstTop);
            drawText(font, sign, lines, widths, maxWidth, firstTop);
        } finally {
            AngelicaText.endCapture(batcher);
        }
        if (AngelicaText.isAnimated(retained.mesh)) {
            retained.freeMesh();
            retained.meshFailed = true;
        }
        return true;
    }

    private static void drawText(FontRenderer font, TileHoloSign sign, List<String> lines, int[] widths, int maxWidth,
        int firstTop) {
        final int lineHeight = font.FONT_HEIGHT + LINE_SPACING;
        int top = firstTop;
        for (int i = 0; i < lines.size(); i++) {
            final String text = lines.get(i);
            if (!text.isEmpty())
                font.drawString(text, lineLeft(sign, widths[i], maxWidth), top, sign.color, sign.dropShadow);
            top += lineHeight;
        }
    }

    private static int lineLeft(TileHoloSign sign, int width, int maxWidth) {
        return switch (sign.align) {
            case LEFT -> -maxWidth / 2;
            case CENTER -> -width / 2;
            case RIGHT -> maxWidth / 2 - width;
        };
    }

    private static void drawBackgrounds(TileHoloSign sign, List<String> lines, int[] widths, int maxWidth, int firstTop,
        int lineHeight) {
        final int fontHeight = Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        final Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setColorRGBA_I(BACKGROUND_COLOR & 0xFFFFFF, BACKGROUND_COLOR >>> 24);
        int top = firstTop;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i)
                .isEmpty()) {
                final int left = lineLeft(sign, widths[i], maxWidth), right = left + widths[i];
                tessellator.addVertex(left - 1, top - 1, 0);
                tessellator.addVertex(left - 1, top + fontHeight, 0);
                tessellator.addVertex(right + 1, top + fontHeight, 0);
                tessellator.addVertex(right + 1, top - 1, 0);
            }
            top += lineHeight;
        }
        tessellator.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static void fillBackgrounds(Object batcher, TileHoloSign sign, List<String> lines, int[] widths,
        int maxWidth, int firstTop) {
        final int fontHeight = Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT;
        final int lineHeight = fontHeight + LINE_SPACING;
        int top = firstTop;
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i)
                .isEmpty()) {
                final int left = lineLeft(sign, widths[i], maxWidth), right = left + widths[i];
                AngelicaText.fillRect(batcher, left - 1, top - 1, right + 1, top + fontHeight, BACKGROUND_COLOR);
            }
            top += lineHeight;
        }
    }

    private static boolean isSignLookedAt(Minecraft mc, TileHoloSign sign) {
        final MovingObjectPosition hit = mc.objectMouseOver;
        return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
            && hit.blockX == sign.xCoord
            && hit.blockY == sign.yCoord
            && hit.blockZ == sign.zCoord;
    }

    private static Cache getCache(Minecraft mc, TileHoloSign sign) {
        if (sign.renderCache instanceof Cache cache && cache.signRevision == sign.revision
            && cache.resourceRevision == HoloSignRenderer.resourceRevision
            && (!cache.showsWorldTime || cache.worldMinute == ViewerText.worldMinute(mc.theWorld))) return cache;
        if (sign.renderCache instanceof Cache old) old.freeMesh();
        final Cache cache = new Cache(sign, mc.theWorld);
        final String playerName = mc.thePlayer == null ? "" : mc.thePlayer.getCommandSenderName();
        if (sign instanceof TileHoloSignPlain) {
            for (String line : sign.shownLines) {
                addLine(cache, TextEffectMarkup.colourCodes(ViewerText.resolve(sign, line, playerName)), true);
            }
        } else if (sign instanceof TileHoloSignLink) {
            final String text = sign.shownLines.isEmpty() ? ""
                : ViewerText.resolve(sign, sign.shownLines.get(0), playerName);
            addLine(cache, text.isEmpty() ? "" : HoloSigns.linkPrefix + UNDERLINE + text, false);
        } else if (sign instanceof TileHoloSignRawJson) {
            for (String line : sign.shownLines) {
                final IChatComponent component = TileHoloSignRawJson
                    .parseOrText(ViewerText.resolve(sign, line, playerName));
                addLine(cache, TextEffectMarkup.colourCodes(component.getFormattedText()), true);
                final HoverEvent hover = findHoverEvent(component);
                cache.hovers.add(hover);
                cache.hoverItems
                    .add(hover != null && hover.getAction() == HoverEvent.Action.SHOW_ITEM ? parseItem(hover) : null);
            }
        }
        sign.renderCache = cache;
        return cache;
    }

    private static void addLine(Cache cache, String line, boolean effectsAllowed) {
        final String stripped = TextEffectMarkup.strip(line);
        final boolean effects = effectsAllowed && ClientMods.gtnlLibLoaded && !stripped.equals(line);
        cache.effectLines.add(effects ? line : stripped);
        cache.plainLines.add(stripped);
        cache.hasEffects |= effects;
    }

    private static HoverEvent findHoverEvent(IChatComponent component) {
        for (Object part : component) {
            final HoverEvent event = ((IChatComponent) part).getChatStyle()
                .getChatHoverEvent();
            if (event != null) return event;
        }
        return null;
    }

    private static ItemStack parseItem(HoverEvent hover) {
        try {
            final NBTBase tag = JsonToNBT.func_150315_a(
                hover.getValue()
                    .getUnformattedText());
            return tag instanceof NBTTagCompound compound ? ItemStack.loadItemStackFromNBT(compound) : null;
        } catch (Exception e) {
            PowerToolClassic.LOG.debug("A holo sign shows an item it cannot read", e);
            return null;
        }
    }

    private static List<String> getHoverLines(Minecraft mc, Cache cache, int line) {
        final HoverEvent hover = cache.hovers.get(line);
        if (hover == null) return Collections.emptyList();
        if (hover.getAction() == HoverEvent.Action.SHOW_TEXT) {
            final List<String> lines = new ObjectArrayList<>();
            Collections.addAll(
                lines,
                hover.getValue()
                    .getFormattedText()
                    .split("\n"));
            return lines;
        }
        final ItemStack stack = cache.hoverItems.get(line);
        if (hover.getAction() != HoverEvent.Action.SHOW_ITEM || stack == null || mc.thePlayer == null) {
            return Collections.emptyList();
        }
        try {
            return ItemTooltips.plain(stack, mc.gameSettings.advancedItemTooltips);
        } catch (RuntimeException e) {
            // The item data comes from the sign's author, and tooltips trust it: a wrong enchantment id throws.
            PowerToolClassic.LOG.warn("A holo sign shows an item whose tooltip fails", e);
            cache.hoverItems.set(line, null);
            return Collections.emptyList();
        }
    }
}
