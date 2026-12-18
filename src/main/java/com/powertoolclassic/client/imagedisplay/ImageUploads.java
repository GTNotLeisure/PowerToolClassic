package com.powertoolclassic.client.imagedisplay;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentTranslation;

import com.powertoolclassic.imagedisplay.PacketImageChunk;
import com.powertoolclassic.imagedisplay.PacketImageOffer;
import com.powertoolclassic.imagedisplay.PacketImageStatus;
import com.powertoolclassic.imagedisplay.PacketUpdateImageDisplay;
import com.powertoolclassic.imagedisplay.TileImageDisplay;
import com.powertoolclassic.imagedisplay.TileImageDisplay.ImageSettings;
import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public class ImageUploads {

    public enum Stage {
        NONE,
        OFFERED,
        SENDING,
        DONE,
        REFUSED
    }

    private static final int CHUNKS_PER_TICK = 2;
    private static final long ANSWER_TIMEOUT_MS = 30_000;

    private static final ImageUploads INSTANCE = new ImageUploads();

    public static Stage stage = Stage.NONE;
    public static String messageKey = "";
    public static Object[] messageArgs = new Object[0];
    public static int sentBytes, totalBytes;

    private static ImageImport.Prepared current;
    private static TileImageDisplay target;
    private static ImageSettings settings;
    private static int imageOffset;
    private static long lastAnswer;

    private ImageUploads() {}

    public static void register() {
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static boolean busy() {
        return stage == Stage.OFFERED || stage == Stage.SENDING;
    }

    public static void start(ImageImport.Prepared prepared, TileImageDisplay display, ImageSettings editorSettings) {
        current = prepared;
        target = display;
        settings = editorSettings;
        imageOffset = 0;
        sentBytes = 0;
        totalBytes = prepared.image.length;
        stage = Stage.OFFERED;
        messageKey = "";
        lastAnswer = Minecraft.getSystemTime();
        ImageStore.cacheOwn(prepared.hash, prepared);
        PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketImageOffer(prepared.hash, prepared.image.length));
    }

    public static void onStatus(PacketImageStatus message) {
        if (current == null || !current.hash.equals(message.hash)) return;
        lastAnswer = Minecraft.getSystemTime();
        switch (message.status) {
            case PacketImageStatus.SEND -> stage = Stage.SENDING;
            case PacketImageStatus.READY -> finish();
            case PacketImageStatus.REFUSED -> refuse(message.key, (Object[]) message.args);
            default -> {}
        }
    }

    private static void finish() {
        settings.sharpPixels = current.nearest;
        settings.pixelateSide = 0;
        PowerToolClassicNetwork.CHANNEL.sendToServer(
            new PacketUpdateImageDisplay(target, settings.copy(), PacketUpdateImageDisplay.IMAGE_SET, current.hash));
        stage = Stage.DONE;
        messageKey = "powertoolclassic.image_display.upload.done";
        messageArgs = new Object[0];
        current = null;
        target = null;
        settings = null;
    }

    private static void refuse(String key, Object... args) {
        stage = Stage.REFUSED;
        messageKey = key;
        messageArgs = args;
        current = null;
        target = null;
        settings = null;
        Minecraft.getMinecraft().thePlayer.addChatMessage(new ChatComponentTranslation(key, args));
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || current == null) return;
        if (Minecraft.getMinecraft().thePlayer == null) {
            current = null;
            target = null;
            settings = null;
            stage = Stage.NONE;
            return;
        }
        if (stage != Stage.OFFERED && stage != Stage.SENDING) return;
        if (stage == Stage.SENDING && imageOffset < current.image.length) {
            for (int i = 0; i < CHUNKS_PER_TICK && imageOffset < current.image.length; i++) {
                imageOffset = sendChunk(current.image, imageOffset);
            }
            lastAnswer = Minecraft.getSystemTime();
            return;
        }
        if (Minecraft.getSystemTime() - lastAnswer > ANSWER_TIMEOUT_MS)
            refuse("powertoolclassic.image_display.upload.no_answer");
    }

    private static int sendChunk(byte[] data, int offset) {
        final int length = Math.min(PacketImageChunk.UPLOAD_CHUNK_BYTES, data.length - offset);
        final byte[] chunk = new byte[length];
        System.arraycopy(data, offset, chunk, 0, length);
        PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketImageChunk(current.hash, offset, chunk));
        sentBytes += length;
        return offset + length;
    }
}
