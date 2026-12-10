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
import java.util.regex.Pattern;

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

import org.lwjgl.opengl.GL11;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.ClientMods;
import com.powertoolclassic.client.panel.ItemTooltips;
import com.powertoolclassic.client.panel.WorldPanel;
import com.powertoolclassic.panel.PanelGeometry;
import com.powertoolclassic.panel.PanelGeometry.Pose;
import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.sign.TileHoloSign;
import com.powertoolclassic.sign.TileHoloSignCommon;
import com.powertoolclassic.sign.TileHoloSignJson;
import com.powertoolclassic.sign.TileHoloSignLink;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class HoloSignRenderer extends TileEntitySpecialRenderer {

    private static final float TEXT_SCALE = 0.025F, DEPTH_SCALE = 0.25F;
    private static final int BACKGROUND_COLOR = 0x40000000;
    private static final int LINE_SPACING = 2;
    private static final long HOVER_REFRESH_TICKS = 10;
    private static final float MOUNTED_MAX_SCALE_FACTOR = 2, MOUNTED_FILL = 0.94F;
    private static final Pattern AMPERSAND_CODE = Pattern.compile("&([0-9a-fk-orA-FK-OR])");
    private static final String SECTION = String.valueOf((char) 0xA7);
    private static final String UNDERLINE = EnumChatFormatting.UNDERLINE.toString();

    private static int resourceRevision;

    // Translated JSON lines are cached per sign, so a language change has to rebuild them.
    public static void onResourcesReloaded() {
        resourceRevision++;
    }

    private static class Cache {

        private final int signRevision;
        private final int resourceRevision = HoloSignRenderer.resourceRevision;
        private final List<String> lines = new ObjectArrayList<>();
        private final List<HoverEvent> hovers = new ObjectArrayList<>();
        private final List<ItemStack> hoverItems = new ObjectArrayList<>();
        private int[] widths;
        private boolean widthsUnicode;
        private List<String> hoverDrawn;
        private int[] hoverWidths;
        private long hoverBuiltTick = Long.MIN_VALUE;
        private boolean hoverAdvanced, hoverUnicode;

        private Cache(int signRevision) {
            this.signRevision = signRevision;
        }
    }

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
        if (!(tile instanceof TileHoloSign sign) || ClientMods.isShadowPass()) return;
        final Minecraft mc = Minecraft.getMinecraft();
        final Cache cache = getCache(mc, sign);
        final boolean showHover = sign instanceof TileHoloSignJson && isLookedAt(mc, sign);
        if (cache.lines.isEmpty()) return;
        final FontRenderer font = func_147498_b();
        if (font == null) return;
        final List<String> drawn;
        final int[] widths;
        if (showHover) {
            refreshHover(mc, font, cache);
            drawn = cache.hoverDrawn;
            widths = cache.hoverWidths;
        } else {
            drawn = cache.lines;
            if (cache.widths == null || cache.widthsUnicode != font.getUnicodeFlag()) {
                cache.widths = measure(font, drawn);
                cache.widthsUnicode = font.getUnicodeFlag();
            }
            widths = cache.widths;
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            final int mainCount = cache.lines.size();
            if (sign.isMounted()) {
                renderMounted(font, sign, drawn, widths, x, y, z);
                return;
            }
            renderFace(font, sign, drawn, widths, mainCount, x, y, z, false);
            if (sign.bidirectional && sign.lock) renderFace(font, sign, drawn, widths, mainCount, x, y, z, true);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void refreshHover(Minecraft mc, FontRenderer font, Cache cache) {
        final long tick = mc.theWorld == null ? 0 : mc.theWorld.getTotalWorldTime();
        final boolean advanced = mc.gameSettings.advancedItemTooltips, unicode = font.getUnicodeFlag();
        if (cache.hoverDrawn != null && tick - cache.hoverBuiltTick < HOVER_REFRESH_TICKS
            && cache.hoverAdvanced == advanced
            && cache.hoverUnicode == unicode) return;
        final List<String> drawn = new ObjectArrayList<>();
        for (int i = 0; i < cache.lines.size(); i++) {
            drawn.add(cache.lines.get(i));
            drawn.addAll(getHoverLines(mc, cache, i));
        }
        cache.hoverDrawn = drawn;
        cache.hoverWidths = measure(font, drawn);
        cache.hoverBuiltTick = tick;
        cache.hoverAdvanced = advanced;
        cache.hoverUnicode = unicode;
    }

    private static int[] measure(FontRenderer font, List<String> lines) {
        final int[] widths = new int[lines.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = font.getStringWidth(lines.get(i));
        }
        return widths;
    }

    private static void renderFace(FontRenderer font, TileHoloSign sign, List<String> lines, int[] widths,
        int mainCount, double x, double y, double z, boolean backFace) {
        GL11.glPushMatrix();
        GL11.glTranslated(x + 0.5, y + 0.5, z + 0.5);
        if (sign.lock) {
            GL11.glRotatef(backFace ? sign.yRotate + 180 : sign.yRotate, 0, 1, 0);
            GL11.glRotatef(backFace ? -sign.xRotate : sign.xRotate, 1, 0, 0);
        } else {
            GL11.glRotatef(-RenderManager.instance.playerViewY, 0, 1, 0);
            GL11.glRotatef(RenderManager.instance.playerViewX, 1, 0, 0);
        }
        GL11.glTranslatef(backFace ? -sign.xOffset : sign.xOffset, sign.yOffset, 0);
        final float scale = TEXT_SCALE * sign.scale;
        GL11.glScalef(-scale, -scale, -DEPTH_SCALE);
        GL11.glTranslatef(0, 0, (backFace ? sign.zOffset : -sign.zOffset) * 4);
        final int lineHeight = font.FONT_HEIGHT + LINE_SPACING;
        drawLines(font, sign, lines, widths, maxWidth(widths), (-mainCount * lineHeight + LINE_SPACING) / 2);
        GL11.glPopMatrix();
    }

    private static void renderMounted(FontRenderer font, TileHoloSign sign, List<String> lines, int[] widths, double x,
        double y, double z) {
        final double relX = x + PanelMount.centerX(sign.mountSide);
        final double relY = y + PanelMount.centerY(sign.mountSide);
        final double relZ = z + PanelMount.centerZ(sign.mountSide);
        final Pose pose = Pose.mounted(sign.mountSide, sign.facing, sign.yRotate);
        if (PanelGeometry.isViewedFromBack(pose, relX, relY, relZ)) return;
        final int lineHeight = font.FONT_HEIGHT + LINE_SPACING;
        final int maxWidth = maxWidth(widths);
        final int textHeight = lines.size() * lineHeight - LINE_SPACING;
        final float scale = Math.min(
            TEXT_SCALE * MOUNTED_MAX_SCALE_FACTOR,
            Math.min(MOUNTED_FILL / (maxWidth + 2), MOUNTED_FILL / (textHeight + 2)));
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glTranslated(relX, relY, relZ);
        WorldPanel.applyPose(pose);
        GL11.glScalef(scale, -scale, scale);
        drawLines(font, sign, lines, widths, maxWidth, -textHeight / 2);
        GL11.glPopMatrix();
    }

    private static int maxWidth(int[] widths) {
        int maxWidth = 0;
        for (int width : widths) {
            maxWidth = Math.max(maxWidth, width);
        }
        return maxWidth;
    }

    private static void drawLines(FontRenderer font, TileHoloSign sign, List<String> lines, int[] widths, int maxWidth,
        int firstTop) {
        final int lineHeight = font.FONT_HEIGHT + LINE_SPACING;
        // The shadow and the text share one plane, so writing depth makes them z-fight.
        GL11.glDepthMask(false);
        if (sign.renderBackground) drawBackgrounds(sign, lines, widths, maxWidth, firstTop, lineHeight);
        int top = firstTop;
        for (int i = 0; i < lines.size(); i++) {
            final String text = lines.get(i);
            if (!text.isEmpty())
                font.drawString(text, lineLeft(sign, widths[i], maxWidth), top, sign.color, sign.dropShadow);
            top += lineHeight;
        }
        GL11.glDepthMask(true);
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
                tessellator.addVertex(left - 1, top + 9, 0);
                tessellator.addVertex(right + 1, top + 9, 0);
                tessellator.addVertex(right + 1, top - 1, 0);
            }
            top += lineHeight;
        }
        tessellator.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static boolean isLookedAt(Minecraft mc, TileHoloSign sign) {
        final MovingObjectPosition hit = mc.objectMouseOver;
        return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
            && hit.blockX == sign.xCoord
            && hit.blockY == sign.yCoord
            && hit.blockZ == sign.zCoord;
    }

    private static Cache getCache(Minecraft mc, TileHoloSign sign) {
        if (sign.renderCache instanceof Cache cache && cache.signRevision == sign.revision
            && cache.resourceRevision == HoloSignRenderer.resourceRevision) return cache;
        final Cache cache = new Cache(sign.revision);
        final String playerName = mc.thePlayer == null ? "" : mc.thePlayer.getCommandSenderName();
        if (sign instanceof TileHoloSignCommon) {
            for (String line : sign.shownLines) {
                cache.lines.add(
                    AMPERSAND_CODE.matcher(sign.withPlayerName(line, playerName))
                        .replaceAll(SECTION + "$1"));
            }
        } else if (sign instanceof TileHoloSignLink) {
            final String text = sign.shownLines.isEmpty() ? ""
                : sign.withPlayerName(sign.shownLines.get(0), playerName);
            cache.lines.add(text.isEmpty() ? "" : HoloSigns.linkPrefix + UNDERLINE + text);
        } else if (sign instanceof TileHoloSignJson) {
            for (String line : sign.shownLines) {
                final IChatComponent component = TileHoloSignJson.parseOrText(sign.withPlayerName(line, playerName));
                cache.lines.add(component.getFormattedText());
                final HoverEvent hover = findHoverEvent(component);
                cache.hovers.add(hover);
                cache.hoverItems
                    .add(hover != null && hover.getAction() == HoverEvent.Action.SHOW_ITEM ? parseItem(hover) : null);
            }
        }
        sign.renderCache = cache;
        return cache;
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
        return ItemTooltips.plain(stack, mc.gameSettings.advancedItemTooltips);
    }
}
