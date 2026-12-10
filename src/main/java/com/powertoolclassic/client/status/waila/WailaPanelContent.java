package com.powertoolclassic.client.status.waila;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.ContentSurface;
import com.powertoolclassic.client.panel.PlainContent;
import com.powertoolclassic.status.TileMachineStatus;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

import it.unimi.dsi.fastutil.ints.Int2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import mcp.mobius.waila.api.IWailaBlock;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataProvider;
import mcp.mobius.waila.api.impl.ConfigHandler;
import mcp.mobius.waila.api.impl.DataAccessorCommon;
import mcp.mobius.waila.api.impl.ModuleRegistrar;
import mcp.mobius.waila.overlay.DisplayUtil;
import mcp.mobius.waila.overlay.OverlayConfig;
import mcp.mobius.waila.overlay.Tooltip;

public class WailaPanelContent implements ContentSurface.Content {

    private static final int[] FRAME_COLORS = new int[3];

    private static final int HEAD = 0, BODY = 1, TAIL = 2;
    private static final int ICON_LEFT = 5, ICON_HALF = 8;
    private static final Set<String> FAILED_PROVIDERS = new ObjectOpenHashSet<>();
    private static final Field TOOLTIP_X = tooltipField("x"), TOOLTIP_Y = tooltipField("y"),
        TOOLTIP_W = tooltipField("w"), TOOLTIP_H = tooltipField("h"), TOOLTIP_HAS_ICON = tooltipField("hasIcon");

    private final Tooltip tooltip;
    private final List<String> lines;
    private final ItemStack stack;
    private final int x, y, w, h;
    private final boolean hasIcon;

    private WailaPanelContent(Tooltip tooltip, List<String> lines, ItemStack stack) throws IllegalAccessException {
        this.tooltip = tooltip;
        this.lines = lines;
        this.stack = stack;
        this.x = TOOLTIP_X.getInt(tooltip);
        this.y = TOOLTIP_Y.getInt(tooltip);
        this.w = TOOLTIP_W.getInt(tooltip);
        this.h = TOOLTIP_H.getInt(tooltip);
        this.hasIcon = TOOLTIP_HAS_ICON.getBoolean(tooltip);
    }

    private static Field tooltipField(String name) {
        try {
            final Field field = Tooltip.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | SecurityException e) {
            PowerToolClassic.LOG.warn("Waila Tooltip has no field {}, status panels fall back to plain text", name, e);
            return null;
        }
    }

    public static int[] frameColors() {
        final int[] colors = FRAME_COLORS;
        colors[0] = OverlayConfig.bgcolor;
        colors[1] = OverlayConfig.gradient1;
        colors[2] = OverlayConfig.gradient2;
        return colors;
    }

    public static ContentSurface.Content build(World world, EntityPlayer player, TileMachineStatus display,
        NBTTagCompound remoteTag, List<String> scannerLines, String[] blacklist) {
        final int x = display.getTargetX(), y = display.getTargetY(), z = display.getTargetZ();
        final int side = sideFacing(display);
        final MovingObjectPosition hit = new MovingObjectPosition(
            x,
            y,
            z,
            side,
            Vec3.createVectorHelper(x + 0.5, y + 0.5, z + 0.5));
        final PanelAccessor accessor = new PanelAccessor(remoteTag);
        accessor.set(world, player, hit);
        accessor.renderingvec = Vec3.createVectorHelper(x - player.posX, y - player.posY, z - player.posZ);
        final ItemStack stack = identify(world, player, hit, accessor, blacklist);
        if (stack == null) return null;
        final StatusSettings settings = display.settings;
        final List<String> lines = new ObjectArrayList<>();
        if (settings.showHead) lines.addAll(section(HEAD, stack, accessor, false, blacklist));
        if (scannerLines != null) {
            lines.addAll(scannerLines);
        } else {
            if (settings.showBody) lines.addAll(section(BODY, stack, accessor, settings.showAdvanced, blacklist));
            if (settings.showTail) lines.addAll(section(TAIL, stack, accessor, false, blacklist));
        }
        if (lines.isEmpty()) return null;
        final ItemStack icon = settings.showIcon ? stack : null;
        if (TOOLTIP_X == null || TOOLTIP_Y == null
            || TOOLTIP_W == null
            || TOOLTIP_H == null
            || TOOLTIP_HAS_ICON == null) {
            return plain(lines, icon);
        }
        final Tooltip tooltip = icon != null ? new Tooltip(lines, icon) : new Tooltip(lines, false);
        try {
            return new WailaPanelContent(tooltip, lines, icon);
        } catch (IllegalAccessException e) {
            return plain(lines, icon);
        }
    }

    private static PlainContent plain(List<String> lines, ItemStack icon) {
        final List<String> stripped = new ObjectArrayList<>();
        for (String line : lines) {
            stripped.add(DisplayUtil.stripWailaSymbols(line));
        }
        return new PlainContent(stripped, icon);
    }

    private static int sideFacing(TileMachineStatus display) {
        final int dx = display.xCoord - display.getTargetX();
        final int dy = display.yCoord - display.getTargetY();
        final int dz = display.zCoord - display.getTargetZ();
        final int ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
        if (ay >= ax && ay >= az) return dy < 0 ? 0 : 1;
        if (az >= ax) return dz < 0 ? 2 : 3;
        return dx < 0 ? 4 : 5;
    }

    private static ItemStack identify(World world, EntityPlayer player, MovingObjectPosition hit,
        PanelAccessor accessor, String[] blacklist) {
        final Block block = accessor.getBlock();
        final IWailaConfigHandler config = ConfigHandler.instance();
        if (block instanceof IWailaBlock wailaBlock) {
            try {
                final ItemStack stack = wailaBlock.getWailaStack(accessor, config);
                if (stack != null) return stack;
            } catch (RuntimeException | LinkageError e) {
                logOnce(block.getClass(), e);
            }
        }
        final ModuleRegistrar registrar = ModuleRegistrar.instance();
        if (registrar.hasStackProviders(block)) {
            for (List<IWailaDataProvider> providers : registrar.getStackProviders(block)
                .values()) {
                if (providers == null) continue;
                for (IWailaDataProvider provider : providers) {
                    if (isBlacklisted(provider, blacklist)) continue;
                    try {
                        final ItemStack stack = provider.getWailaStack(accessor, config);
                        if (stack != null) return stack;
                    } catch (RuntimeException | LinkageError e) {
                        logOnce(provider.getClass(), e);
                    }
                }
            }
        }
        try {
            final ItemStack picked = block.getPickBlock(hit, world, hit.blockX, hit.blockY, hit.blockZ, player);
            if (picked != null && picked.getItem() != null) return picked;
        } catch (RuntimeException e) {
            logOnce(block.getClass(), e);
        }
        return Item.getItemFromBlock(block) == null ? null : new ItemStack(block, 1, accessor.getMetadata());
    }

    private static List<String> section(int section, ItemStack stack, PanelAccessor accessor, boolean advanced,
        String[] blacklist) {
        List<String> tip = new ObjectArrayList<>();
        final Block block = accessor.getBlock();
        final IWailaConfigHandler config = ConfigHandler.instance();
        if (block instanceof IWailaBlock wailaBlock) {
            try {
                final List<String> result = switch (section) {
                    case HEAD -> wailaBlock.getWailaHead(stack, tip, accessor, config);
                    case BODY -> wailaBlock.getWailaBody(stack, tip, accessor, config);
                    default -> wailaBlock.getWailaTail(stack, tip, accessor, config);
                };
                if (result != null) tip = result;
            } catch (RuntimeException | LinkageError e) {
                logOnce(block.getClass(), e);
            }
            return tip;
        }
        final Map<Integer, List<IWailaDataProvider>> providers = new Int2ObjectRBTreeMap<>();
        providers.putAll(providersFor(section, block));
        if (accessor.getTileEntity() != null) providers.putAll(providersFor(section, accessor.getTileEntity()));
        for (List<IWailaDataProvider> list : providers.values()) {
            if (list == null) continue;
            for (IWailaDataProvider provider : list) {
                if (isBlacklisted(provider, blacklist)) continue;
                try {
                    final List<String> result = callProvider(section, provider, stack, tip, accessor, config, advanced);
                    if (result != null) tip = result;
                } catch (RuntimeException | LinkageError e) {
                    logOnce(provider.getClass(), e);
                }
            }
        }
        return tip;
    }

    private static Map<Integer, List<IWailaDataProvider>> providersFor(int section, Object target) {
        final ModuleRegistrar registrar = ModuleRegistrar.instance();
        return switch (section) {
            case HEAD -> registrar.getHeadProviders(target);
            case BODY -> registrar.getBodyProviders(target);
            default -> registrar.getTailProviders(target);
        };
    }

    private static List<String> callProvider(int section, IWailaDataProvider provider, ItemStack stack,
        List<String> tip, PanelAccessor accessor, IWailaConfigHandler config, boolean advanced) {
        switch (section) {
            case HEAD:
                return provider.getWailaHead(stack, tip, accessor, config);
            case BODY:
                List<String> body = provider.getWailaBody(stack, tip, accessor, config);
                if (body == null) body = tip;
                if (advanced && provider.hasWailaAdvancedBody(stack, accessor, config)) {
                    body = provider.getWailaAdvancedBody(stack, body, accessor, config);
                }
                return body;
            default:
                return provider.getWailaTail(stack, tip, accessor, config);
        }
    }

    private static boolean isBlacklisted(Object provider, String[] blacklist) {
        final String name = provider.getClass()
            .getName();
        for (String prefix : blacklist) {
            if (!prefix.isEmpty() && name.startsWith(prefix)) return true;
        }
        return false;
    }

    private static void logOnce(Class<?> source, Throwable error) {
        if (FAILED_PROVIDERS.add(source.getName())) {
            PowerToolClassic.LOG.warn(
                "Waila provider {} failed on a status panel; later failures are not logged",
                source.getName(),
                error);
        }
    }

    @Override
    public int getWidth() {
        return w + 1;
    }

    @Override
    public int getHeight() {
        return h + 1;
    }

    @Override
    public String getKey() {
        final String icon = hasIcon && stack != null && stack.getItem() != null
            ? Item.getIdFromItem(stack.getItem()) + ":" + stack.getItemDamage()
            : "-";
        return "waila|" + w + "x" + h + "|" + icon + "|" + String.join("\n", lines);
    }

    @Override
    public String getTitle() {
        if (lines.isEmpty()) return "";
        final String title = EnumChatFormatting
            .getTextWithoutFormattingCodes(DisplayUtil.stripWailaSymbols(lines.get(0)));
        return title == null ? "" : title;
    }

    @Override
    public void draw() {
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glTranslatef(-x, -y, 0);
            GL11.glDisable(GL12.GL_RESCALE_NORMAL);
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            tooltip.draw();
            GL11.glDisable(GL11.GL_BLEND);
            tooltip.draw2nd();
            if (hasIcon && stack != null && stack.getItem() != null) {
                RenderHelper.enableGUIStandardItemLighting();
                GL11.glEnable(GL12.GL_RESCALE_NORMAL);
                DisplayUtil.renderStack(x + ICON_LEFT, y + h / 2 - ICON_HALF, stack);
            }
        } finally {
            RenderHelper.disableStandardItemLighting();
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    // Waila's own accessor would send Waila's request packet and fall back to a per-call writeToNBT.
    private static class PanelAccessor extends DataAccessorCommon {

        private final NBTTagCompound remoteTag;
        private NBTTagCompound localTag;

        private PanelAccessor(NBTTagCompound remoteTag) {
            this.remoteTag = remoteTag;
        }

        @Override
        public NBTTagCompound getNBTData() {
            if (remoteTag != null) return remoteTag;
            if (tileEntity == null) return null;
            if (localTag == null) {
                localTag = new NBTTagCompound();
                try {
                    tileEntity.writeToNBT(localTag);
                } catch (RuntimeException e) {
                    PowerToolClassic.LOG.debug("Writing client tile data for a status panel failed", e);
                }
            }
            return localTag;
        }

        @Override
        public boolean isTimeElapsed(long time) {
            return false;
        }
    }
}
