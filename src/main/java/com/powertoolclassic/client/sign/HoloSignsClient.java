package com.powertoolclassic.client.sign;

import java.awt.Desktop;
import java.net.URI;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiConfirmOpenLink;
import net.minecraft.client.gui.GuiYesNoCallback;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.event.ClickEvent;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.permission.ClientEditPermission;
import com.powertoolclassic.sign.BlockHoloSign;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.sign.PacketSignInteract;
import com.powertoolclassic.sign.SignType;
import com.powertoolclassic.sign.TileHoloSign;
import com.powertoolclassic.sign.TileHoloSignJson;
import com.powertoolclassic.sign.TileHoloSignLink;

import cpw.mods.fml.client.registry.ClientRegistry;

public class HoloSignsClient {

    private HoloSignsClient() {}

    public static void init() {
        final HoloSignRenderer renderer = new HoloSignRenderer();
        HoloSigns.interactHandler = message -> handleInteract(
            message.x,
            message.y,
            message.z,
            message.action == PacketSignInteract.ACTION_EDIT);
        ((IReloadableResourceManager) Minecraft.getMinecraft()
            .getResourceManager()).registerReloadListener(manager -> HoloSignRenderer.onResourcesReloaded());
        for (SignType type : SignType.values()) {
            ClientRegistry.bindTileEntitySpecialRenderer(
                type.createTile()
                    .getClass(),
                renderer);
        }
        BlockHoloSign.clientPassThrough = HoloSignsClient::passesThrough;
    }

    private static boolean passesThrough(TileHoloSign sign) {
        final EntityClientPlayerMP player = Minecraft.getMinecraft().thePlayer;
        if (player == null || player.capabilities.isCreativeMode) return false;
        return !ClientEditPermission.canEdit(sign.owner, sign.ownerTeam);
    }

    public static void handleInteract(int x, int y, int z, boolean edit) {
        final Minecraft mc = Minecraft.getMinecraft();
        mc.func_152344_a(() -> {
            final World world = mc.theWorld;
            if (world == null) return;
            final TileEntity tile = world.getTileEntity(x, y, z);
            if (!(tile instanceof TileHoloSign sign)) return;
            if (edit) {
                HoloSignGui.open(sign);
            } else {
                use(mc, sign);
            }
        });
    }

    private static void use(Minecraft mc, TileHoloSign sign) {
        if (sign instanceof TileHoloSignLink link) {
            openLink(mc, link.url);
            return;
        }
        if (!(sign instanceof TileHoloSignJson json)) return;
        final ClickEvent event = json.findClickEvent(mc.thePlayer.getCommandSenderName());
        if (event == null) return;
        if (event.getAction() == ClickEvent.Action.OPEN_URL) {
            openLink(mc, event.getValue());
        } else if (event.getAction() == ClickEvent.Action.SUGGEST_COMMAND) {
            mc.displayGuiScreen(new GuiChat(event.getValue()));
        }
    }

    public static void openLink(Minecraft mc, String address) {
        final URI uri = TileHoloSignLink.parseWebLink(address);
        if (uri == null) {
            mc.thePlayer.addChatMessage(new ChatComponentTranslation("powertoolclassic.sign.bad_url"));
            return;
        }
        mc.displayGuiScreen(new GuiConfirmOpenLink(new LinkCallback(mc, uri), uri.toString(), 0, false));
    }

    private static class LinkCallback implements GuiYesNoCallback {

        private final Minecraft mc;
        private final URI uri;

        private LinkCallback(Minecraft mc, URI uri) {
            this.mc = mc;
            this.uri = uri;
        }

        @Override
        public void confirmClicked(boolean result, int id) {
            if (result) {
                try {
                    Desktop.getDesktop()
                        .browse(uri);
                } catch (Exception e) {
                    PowerToolClassic.LOG.warn("Could not open link {}", uri, e);
                }
            }
            mc.displayGuiScreen(null);
        }
    }
}
