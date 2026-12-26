package com.powertoolclassic.imagedisplay;

// A lang key with the numbers its text needs, so the numbers never depend on how the key is spelled.
public class ImageRefusal {

    private static final String KEY = "powertoolclassic.image_display.refused.";
    public static final String BUSY = KEY + "busy", BANNED_IMAGE = KEY + "banned_image",
        BANNED_PLAYER = KEY + "banned_player", DISABLED = KEY + "disabled", OPERATORS_ONLY = KEY + "operators_only",
        INVALID = KEY + "invalid", FILE_TOO_LARGE = KEY + "file_too_large", SIDE_TOO_LONG = KEY + "side_too_long",
        TOO_MANY_FRAMES = KEY + "too_many_frames", TOO_MANY_PIXELS = KEY + "too_many_pixels", QUOTA = KEY + "quota",
        SERVER_FULL = KEY + "server_full", STORAGE = KEY + "storage", LINK_QUOTA = KEY + "link_quota",
        LINKS_FULL = KEY + "links_full";

    public final String key;
    public final Object[] args;

    public ImageRefusal(String key, Object... args) {
        this.key = key;
        this.args = args;
    }

    public static ImageRefusal fileTooLarge() {
        return new ImageRefusal(FILE_TOO_LARGE, ImageDisplayConfig.maxFileMegabytes);
    }

    public static ImageRefusal quota() {
        return new ImageRefusal(QUOTA, ImageDisplayConfig.playerQuotaMegabytes);
    }

    public static ImageRefusal serverFull() {
        return new ImageRefusal(SERVER_FULL);
    }
}
