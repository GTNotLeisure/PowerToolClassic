package com.powertoolclassic.client.imagedisplay;

import net.minecraft.client.Minecraft;

import com.powertoolclassic.imagedisplay.PacketImageLinkRequest;
import com.powertoolclassic.imagedisplay.PacketImageLinks;
import com.powertoolclassic.imagedisplay.TileImageDisplay;
import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;

// Displays carry only a link id. The links of displays being drawn are asked for in small batches by position, so
// the server only answers for displays the player can actually see.
public class ImageLinkTable {

    private static final long ASK_AGAIN_MS = 10_000;
    private static final int SEND_TICKS = 5;

    public static class Link {

        public final String url;
        public final boolean banned;

        public Link(String url, boolean banned) {
            this.url = url;
            this.banned = banned;
        }
    }

    private static final Int2ObjectOpenHashMap<Link> LINKS = new Int2ObjectOpenHashMap<>();
    private static final Int2LongOpenHashMap ASKED = new Int2LongOpenHashMap();
    private static final IntArrayList WANTED = new IntArrayList();
    private static final ImageLinkTable INSTANCE = new ImageLinkTable();
    private static int ticks;

    private ImageLinkTable() {}

    public static void register() {
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static Link find(TileImageDisplay display) {
        final Link link = LINKS.get(display.linkId);
        if (link != null) return link;
        final long now = Minecraft.getSystemTime();
        if (now - ASKED.get(display.linkId) < ASK_AGAIN_MS || WANTED.size() / 3 >= PacketImageLinkRequest.MAX_PLACES)
            return null;
        ASKED.put(display.linkId, now);
        WANTED.add(display.xCoord);
        WANTED.add(display.yCoord);
        WANTED.add(display.zCoord);
        return null;
    }

    public static void receive(PacketImageLinks message) {
        for (int i = 0; i < message.ids.length; i++) {
            final Link old = LINKS.put(message.ids[i], new Link(message.links[i], message.banned[i]));
            ASKED.remove(message.ids[i]);
            if (old != null && message.banned[i] && !old.banned) ImageStore.releaseLink(message.ids[i]);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++ticks < SEND_TICKS || WANTED.isEmpty()) return;
        ticks = 0;
        PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketImageLinkRequest(WANTED.toIntArray()));
        WANTED.clear();
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        LINKS.clear();
        ASKED.clear();
        WANTED.clear();
    }
}
