package com.powertoolclassic.client.sign;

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

import com.gtnewhorizon.gtnhlib.util.FilesUtil;
import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.permission.ClientEditPermission;
import com.powertoolclassic.network.WebLinks;
import com.powertoolclassic.sign.BlockHoloSign;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.sign.PacketSignInteract;
import com.powertoolclassic.sign.SignType;
import com.powertoolclassic.sign.TileHoloSign;
import com.powertoolclassic.sign.TileHoloSignLink;
import com.powertoolclassic.sign.TileHoloSignPlain;
import com.powertoolclassic.sign.TileHoloSignRawJson;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;

public class HoloSignsClient {

    private HoloSignsClient() {}

    public static void init() {
        ClientMods.registerChangingBounds(TileHoloSignPlain.class, TileHoloSignLink.class, TileHoloSignRawJson.class);
        final HoloSignRenderer renderer = new HoloSignRenderer();
        FMLCommonHandler.instance()
            .bus()
            .register(renderer);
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
        if (!(sign instanceof TileHoloSignRawJson json)) return;
        final ClickEvent event = json.findClickEvent(mc.thePlayer.getCommandSenderName());
        if (event == null) return;
        if (event.getAction() == ClickEvent.Action.OPEN_URL) {
            openLink(mc, event.getValue());
        } else if (event.getAction() == ClickEvent.Action.SUGGEST_COMMAND) {
            mc.displayGuiScreen(new GuiChat(event.getValue()));
        }
    }

    public static void openLink(Minecraft mc, String address) {
        final URI uri = WebLinks.parse(address);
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
                FilesUtil.openUri(uri);
            }
            mc.displayGuiScreen(null);
        }
    }
}
