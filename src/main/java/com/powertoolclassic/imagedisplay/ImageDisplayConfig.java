package com.powertoolclassic.imagedisplay;

import java.util.Collections;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.config.Configuration;

import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.permission.EditPermission;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

public class ImageDisplayConfig {

    public static final String REGISTRY_NAME = "image_display", CONFIG_CATEGORY = REGISTRY_NAME;
    public static final PlacementLimits LIMITS = PlacementLimits
        .register(4, CONFIG_CATEGORY, PlacementLimits.PANEL_MIN_SCALE);
    public static final String MODE_OFF = "off", MODE_OPS = "ops", MODE_ALL = "all";
    public static final String[] MODES = { MODE_OFF, MODE_OPS, MODE_ALL };
    public static final int MAX_FILE_MEGABYTES = 8, MAX_IMAGE_SIDE = 2048;
    public static final int MAX_ANIMATED_PIXELS = 16 * 1024 * 1024;

    public static final String DEFAULT_UPLOAD_MODE = MODE_ALL;
    public static String uploadMode = DEFAULT_UPLOAD_MODE;
    public static final int DEFAULT_MAX_FILE_MEGABYTES = 2;
    public static int maxFileMegabytes = DEFAULT_MAX_FILE_MEGABYTES;
    public static final int DEFAULT_MAX_STATIC_SIDE = 1024;
    public static int maxStaticSide = DEFAULT_MAX_STATIC_SIDE;
    public static final int DEFAULT_MAX_ANIMATED_SIDE = 512;
    public static int maxAnimatedSide = DEFAULT_MAX_ANIMATED_SIDE;
    public static final int DEFAULT_MAX_FRAMES = 150;
    public static int maxFrames = DEFAULT_MAX_FRAMES;
    public static final int DEFAULT_MAX_ANIMATED_PIXELS = 4_000_000;
    public static int maxAnimatedPixels = DEFAULT_MAX_ANIMATED_PIXELS;
    public static final int DEFAULT_PLAYER_QUOTA_MEGABYTES = 32;
    public static int playerQuotaMegabytes = DEFAULT_PLAYER_QUOTA_MEGABYTES;
    public static final int DEFAULT_SERVER_QUOTA_MEGABYTES = 1024;
    public static int serverQuotaMegabytes = DEFAULT_SERVER_QUOTA_MEGABYTES;
    public static final int DEFAULT_PLAYER_SEND_KILOBYTES = 16;
    public static int playerSendKilobytes = DEFAULT_PLAYER_SEND_KILOBYTES;
    public static final int DEFAULT_SERVER_SEND_KILOBYTES = 128;
    public static int serverSendKilobytes = DEFAULT_SERVER_SEND_KILOBYTES;
    public static final int DEFAULT_UNUSED_DELETE_HOURS = 72;
    public static int unusedDeleteHours = DEFAULT_UNUSED_DELETE_HOURS;
    public static final String DEFAULT_LINK_MODE = MODE_ALL;
    public static String linkMode = DEFAULT_LINK_MODE;
    public static final String[] DEFAULT_LINK_ALLOWED_HOSTS = {};
    public static List<String> linkAllowedHosts = Collections.emptyList();
    public static final int DEFAULT_PLAYER_LINK_LIMIT = 256;
    public static int playerLinkLimit = DEFAULT_PLAYER_LINK_LIMIT;
    public static final int DEFAULT_SERVER_LINK_LIMIT = 4096;
    public static int serverLinkLimit = DEFAULT_SERVER_LINK_LIMIT;

    public static final int DEFAULT_VIDEO_MEMORY_MEGABYTES = 128;
    public static int videoMemoryMegabytes = DEFAULT_VIDEO_MEMORY_MEGABYTES;
    public static final int DEFAULT_DISK_CACHE_MEGABYTES = 256;
    public static int diskCacheMegabytes = DEFAULT_DISK_CACHE_MEGABYTES;
    public static final int DEFAULT_FULL_IMAGE_DISTANCE = 32;
    public static int fullImageDistance = DEFAULT_FULL_IMAGE_DISTANCE;
    public static final boolean DEFAULT_LOAD_OTHERS_IMAGES = true;
    public static boolean loadOthersImages = DEFAULT_LOAD_OTHERS_IMAGES;
    public static final boolean DEFAULT_LOAD_LINK_IMAGES = true;
    public static boolean loadLinkImages = DEFAULT_LOAD_LINK_IMAGES;

    private ImageDisplayConfig() {}

    public static long megabytes(int megabytes) {
        return megabytes * ImageDisplays.BYTES_PER_MEGABYTE;
    }

    public static long maxFileBytes() {
        return megabytes(maxFileMegabytes);
    }

    public static boolean allows(String mode, EntityPlayer player) {
        return MODE_ALL.equals(mode) || MODE_OPS.equals(mode) && EditPermission.isOperator(player);
    }

    public static void loadConfig(Configuration configuration) {
        LIMITS.loadConfig(configuration);
        configuration.setCategoryComment(CONFIG_CATEGORY, "Image display");
        uploadMode = configuration.getString(
            "uploadMode",
            CONFIG_CATEGORY,
            DEFAULT_UPLOAD_MODE,
            "Who may upload new images: off, ops or all. Images already on the server stay usable.",
            MODES);
        maxFileMegabytes = configuration.getInt(
            "maxFileMegabytes",
            CONFIG_CATEGORY,
            DEFAULT_MAX_FILE_MEGABYTES,
            1,
            MAX_FILE_MEGABYTES,
            "Largest stored image file (in MB). Pictures are shrunk on the uploader's computer to fit.");
        maxStaticSide = configuration.getInt(
            "maxStaticSide",
            CONFIG_CATEGORY,
            DEFAULT_MAX_STATIC_SIDE,
            64,
            MAX_IMAGE_SIDE,
            "Longest side (in pixels) of a still image.");
        maxAnimatedSide = configuration.getInt(
            "maxAnimatedSide",
            CONFIG_CATEGORY,
            DEFAULT_MAX_ANIMATED_SIDE,
            32,
            MAX_IMAGE_SIDE,
            "Longest side (in pixels) of an animation.");
        maxFrames = configuration.getInt(
            "maxFrames",
            CONFIG_CATEGORY,
            DEFAULT_MAX_FRAMES,
            2,
            1000,
            "Most frames an animation keeps. Extra frames are dropped evenly and playback speed is kept.");
        maxAnimatedPixels = configuration.getInt(
            "maxAnimatedPixels",
            CONFIG_CATEGORY,
            DEFAULT_MAX_ANIMATED_PIXELS,
            65536,
            MAX_ANIMATED_PIXELS,
            "Frames x width x height allowed for one animation.");
        playerQuotaMegabytes = configuration.getInt(
            "playerQuotaMegabytes",
            CONFIG_CATEGORY,
            DEFAULT_PLAYER_QUOTA_MEGABYTES,
            1,
            65536,
            "Image storage (in MB) each player may use.");
        serverQuotaMegabytes = configuration.getInt(
            "serverQuotaMegabytes",
            CONFIG_CATEGORY,
            DEFAULT_SERVER_QUOTA_MEGABYTES,
            1,
            1048576,
            "Total image storage (in MB) for the world.");
        playerSendKilobytes = configuration.getInt(
            "playerSendKilobytes",
            CONFIG_CATEGORY,
            DEFAULT_PLAYER_SEND_KILOBYTES,
            1,
            4096,
            "Image data (in KB) sent to one player per tick.");
        serverSendKilobytes = configuration.getInt(
            "serverSendKilobytes",
            CONFIG_CATEGORY,
            DEFAULT_SERVER_SEND_KILOBYTES,
            1,
            65536,
            "Image data (in KB) sent to all players together per tick.");
        unusedDeleteHours = configuration.getInt(
            "unusedDeleteHours",
            CONFIG_CATEGORY,
            DEFAULT_UNUSED_DELETE_HOURS,
            1,
            87600,
            "Images no display has shown for this many hours are deleted.");
        linkMode = configuration.getString(
            "linkMode",
            CONFIG_CATEGORY,
            DEFAULT_LINK_MODE,
            "Who may set an image from a web link: off, ops or all. The server stores only the link; each player downloads it.",
            MODES);
        linkAllowedHosts = new ObjectArrayList<>(
            configuration.getStringList(
                "linkAllowedHosts",
                CONFIG_CATEGORY,
                DEFAULT_LINK_ALLOWED_HOSTS,
                "Sites image links may come from (subdomains included). Empty allows any public site. Links to this computer or the local network are refused unless their site is listed here."));
        playerLinkLimit = configuration.getInt(
            "playerLinkLimit",
            CONFIG_CATEGORY,
            DEFAULT_PLAYER_LINK_LIMIT,
            1,
            65536,
            "Different image links each player may add. A link no display has shown for unusedDeleteHours stops counting.");
        serverLinkLimit = configuration.getInt(
            "serverLinkLimit",
            CONFIG_CATEGORY,
            DEFAULT_SERVER_LINK_LIMIT,
            1,
            65536,
            "Different image links the world may hold.");
        videoMemoryMegabytes = configuration.getInt(
            "videoMemoryMegabytes",
            CONFIG_CATEGORY,
            DEFAULT_VIDEO_MEMORY_MEGABYTES,
            16,
            2048,
            "Client only: video memory (in MB) for image displays; the least recently seen images are dropped first.");
        diskCacheMegabytes = configuration.getInt(
            "diskCacheMegabytes",
            CONFIG_CATEGORY,
            DEFAULT_DISK_CACHE_MEGABYTES,
            16,
            65536,
            "Client only: downloaded images kept on disk (in MB); the oldest are deleted first.");
        fullImageDistance = configuration.getInt(
            "fullImageDistance",
            CONFIG_CATEGORY,
            DEFAULT_FULL_IMAGE_DISTANCE,
            4,
            256,
            "Client only: within this many blocks the full image loads and animations play; further away a thumbnail is shown. Bigger images reach further (up to twice).");
        loadOthersImages = configuration.getBoolean(
            "loadOthersImages",
            CONFIG_CATEGORY,
            DEFAULT_LOAD_OTHERS_IMAGES,
            "Client only: when off, images uploaded by other players are not downloaded or shown.");
        loadLinkImages = configuration.getBoolean(
            "loadLinkImages",
            CONFIG_CATEGORY,
            DEFAULT_LOAD_LINK_IMAGES,
            "Client only: when off, images set from a web link are not downloaded. Downloading a link shows your IP address to that site.");
    }
}
